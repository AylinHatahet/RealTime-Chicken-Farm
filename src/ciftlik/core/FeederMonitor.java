package ciftlik.core;

import ciftlik.model.ChickenSnapshot;
import ciftlik.model.ChickenSpec;
import ciftlik.model.SimulationEvent;
import ciftlik.model.SimulationEvent.Type;
import ciftlik.model.Snapshot;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.concurrent.locks.Condition;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Yemlik: paylaşılan kaynağın monitörü ve kesintili (preemptive) EDF çizelgeleyicisi.
 *
 * <p>Her simülasyon saniyesi iki fazdan oluşur:</p>
 * <ol>
 *   <li><b>İlerleme:</b> Saat thread'i tüm canlı tavukları uyandırır; her tavuk kendi
 *       thread'inde durumunu bir saniye ilerletir ve rapor verir.</li>
 *   <li><b>Çizelgeleme:</b> Herkes rapor verdikten sonra EDF kuralı tek seferde uygulanır.
 *       Böylece sonuç, thread'lerin işletim sistemince hangi sırada çalıştırıldığına
 *       bağlı olmaz.</li>
 * </ol>
 *
 * <p>Tüm paylaşılan veri tek bir {@link ReentrantLock} ile korunur.</p>
 */
public final class FeederMonitor {

    /** Yemlikte aynı anda yemek yiyebilecek tavuk sayısı. */
    public static final int CAPACITY = 3;

    private final ReentrantLock lock = new ReentrantLock();
    /** Saat thread'i, tüm tavuklar saniyeyi bitirene kadar burada bekler. */
    private final Condition allReported = lock.newCondition();
    /** Her tavuğun kendi bekleme koşulu: yalnızca ilgili thread uyandırılır. */
    private final List<Condition> wakeUps = new ArrayList<>();

    private final List<Chicken> chickens = new ArrayList<>();
    /** Yemlikte oturanlar (kritik kaynak, en fazla CAPACITY eleman). */
    private final Set<Chicken> eating = new LinkedHashSet<>();
    /** Bekleyen aç tavuklar; başında her zaman en yakın deadline vardır. */
    private final PriorityQueue<Chicken> readyQueue = new PriorityQueue<>(Chicken.EDF_ORDER);

    private final List<SimulationEvent> eventLog = new ArrayList<>();
    private final List<SimulationEvent> secondEvents = new ArrayList<>();
    private final SatietyRecorder recorder;
    private final boolean strictDeadline;
    private final int duration;

    private int now = 0;
    private int pendingReports = 0;
    private boolean stopped = false;

    FeederMonitor(List<ChickenSpec> specs, int duration, boolean strictDeadline) {
        this.duration = duration;
        this.strictDeadline = strictDeadline;
        for (ChickenSpec spec : specs) {
            chickens.add(new Chicken(spec, this));
            wakeUps.add(lock.newCondition());
        }
        this.recorder = new SatietyRecorder(specs.size(), duration);
        for (Chicken c : chickens) {
            recorder.record(0, c.id(), c.satietyPercent(0));
        }
    }

    List<Chicken> chickens() {
        return chickens;
    }

    // ------------------------------------------------------------------
    // Tavuk thread'lerinin kullandığı metotlar
    // ------------------------------------------------------------------

    /**
     * Tavuk thread'i yeni saniye başlayana kadar uyur.
     *
     * @return yeni saniye; simülasyon durduysa -1
     */
    int awaitNextSecond(Chicken chicken, int lastSecond) throws InterruptedException {
        lock.lock();
        try {
            // while döngüsü: sahte uyanmalara (spurious wakeup) karşı koşul tekrar denetlenir.
            while (now == lastSecond && !stopped) {
                wakeUps.get(chicken.id()).await();
            }
            return stopped ? -1 : now;
        } finally {
            lock.unlock();
        }
    }

    /**
     * Tavuk bir saniye yaşar ve sonucu yemliğe bildirir.
     *
     * @return tavuk hâlâ yaşıyorsa true
     */
    boolean liveOneSecond(Chicken chicken) {
        lock.lock();
        try {
            int deadlineBefore = chicken.deadline();
            switch (chicken.advance(now, strictDeadline)) {
                case ACIKTI -> {
                    readyQueue.add(chicken);       // yemlik talebi
                    log(Type.ACIKTI, chicken, "acıktı, mutlak deadline D=" + chicken.deadline());
                }
                case DOYDU -> {
                    eating.remove(chicken);        // yer boşaldı
                    log(Type.DOYDU, chicken, "tam doydu, " + chicken.spec().t() + " sn tok");
                }
                case OLDU -> {
                    boolean wasEating = eating.remove(chicken);
                    readyQueue.remove(chicken);
                    log(Type.OLDU, chicken, "açlıktan öldü (D=" + deadlineBefore + ", "
                            + (wasEating ? "yemek yerken süre doldu" : "yer bulamadı") + ")");
                }
                default -> { }
            }
            if (--pendingReports == 0) {
                allReported.signal();
            }
            return chicken.isAlive();
        } finally {
            lock.unlock();
        }
    }

    // ------------------------------------------------------------------
    // Saat thread'inin kullandığı metotlar
    // ------------------------------------------------------------------

    /** Simülasyonu bir saniye ilerletir ve yeni görüntüyü döndürür. */
    Snapshot runSecond() throws InterruptedException {
        lock.lock();
        try {
            now++;
            secondEvents.clear();

            // Faz 1: canlı tavukları uyandır ve hepsinin raporunu bekle.
            pendingReports = 0;
            for (Chicken c : chickens) {
                if (c.isAlive()) {
                    pendingReports++;
                    wakeUps.get(c.id()).signal();
                }
            }
            while (pendingReports > 0) {
                allReported.await();   // await kilidi bırakır; tavuklar sırayla girer
            }

            // Kayıt, çizelgelemeden ÖNCE alınır: açlığın en derin noktası kaybolmaz.
            for (Chicken c : chickens) {
                recorder.record(now, c.id(), c.satietyPercent(now));
            }

            // Faz 2: EDF çizelgeleme (son saniyede yeni atama yapılmaz).
            secondEvents.sort(Comparator.comparingInt(SimulationEvent::chickenId));
            if (now < duration) {
                schedule();
            }
            eventLog.addAll(secondEvents);
            return buildSnapshot();
        } finally {
            lock.unlock();
        }
    }

    /**
     * Kesintili EDF. Kuyruğun başındaki (en acil) tavuk için:
     * boş yer varsa oturtulur; yoksa içerideki en uzak deadline'lı tavuktan
     * <i>kesin olarak</i> daha acilse o tavuk kovulur.
     */
private void schedule() {
        while (!readyQueue.isEmpty()) {
            Chicken urgent = readyQueue.peek();
            if (eating.size() >= CAPACITY) {
                int urgentRemaining = urgent.deadline() - now;
                Chicken victim;
                if (urgentRemaining <= 2) {
                    // Dışarıdaki tavuk kritik eşikteyse, içeride yemeği en çok ilerlemiş
                    // (tam doygunluğa en yakın) tavuğu kov ki masayı hızlı boşaltsın.
                    victim = eating.stream()
                            .max(Comparator.<Chicken>comparingDouble(c -> (double) c.eaten() / c.spec().c())
                                    .thenComparingInt(Chicken::deadline))
                            .orElseThrow();
                } else {
                    victim = eating.stream().max(Chicken.EDF_ORDER).orElseThrow();
                    if (urgent.deadline() >= victim.deadline()) {
                        break;
                    }
                }
                preempt(victim, urgent);
            }
            readyQueue.poll();
            urgent.sit(now);
            eating.add(urgent);
            log(Type.OTURDU, urgent, "yemliğe oturdu (D=" + urgent.deadline() + ")");
        }
        if (eating.size() > CAPACITY) {
            throw new IllegalStateException("Kritik alan ihlali: yemlik kapasitesi aşıldı");
        }
    }

    private void preempt(Chicken victim, Chicken urgent) {
        int victimDeadline = victim.deadline();
        int eatenSeconds = victim.eaten();
        eating.remove(victim);
        int partial = victim.preempt();
        log(Type.KOVULDU, victim, "Tavuk " + urgent.id() + " (D=" + urgent.deadline()
                + ") için kovuldu (D=" + victimDeadline + "): " + eatenSeconds + "/"
                + victim.spec().c() + " sn yedi, " + partial + " sn tokluk kazandı");
    }

    /** İlk görüntü (t=0). */
    Snapshot initialSnapshot() {
        lock.lock();
        try {
            return buildSnapshot();
        } finally {
            lock.unlock();
        }
    }

    /** Bekleyen tüm tavuk thread'lerini uyandırıp sonlanmalarını sağlar. */
    void shutdown() {
        lock.lock();
        try {
            stopped = true;
            wakeUps.forEach(Condition::signal);
        } finally {
            lock.unlock();
        }
    }

    SimulationResult result() {
        lock.lock();
        try {
            List<ChickenSnapshot> last = buildSnapshot().chickens();
            return new SimulationResult(last, List.copyOf(eventLog), recorder);
        } finally {
            lock.unlock();
        }
    }

    private Snapshot buildSnapshot() {
        List<ChickenSnapshot> states = chickens.stream()
                .map(c -> c.snapshot(now, strictDeadline)).toList();
        List<Integer> seated = eating.stream().map(Chicken::id).toList();
        List<Integer> waiting = readyQueue.stream().sorted(Chicken.EDF_ORDER)
                .map(Chicken::id).toList();
        return new Snapshot(now, states, seated, waiting, List.copyOf(secondEvents));
    }

    private void log(Type type, Chicken chicken, String message) {
        secondEvents.add(new SimulationEvent(now, type, chicken.id(), message));
    }
}
