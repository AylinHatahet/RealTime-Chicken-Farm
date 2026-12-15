package ciftlik.core;

import ciftlik.model.ChickenSnapshot;
import ciftlik.model.ChickenSpec;
import ciftlik.model.ChickenState;
import java.util.Comparator;

/**
 * Tek bir tavuk. Her tavuk kendi thread'inde çalışır ({@link Runnable}).
 *
 * <p>Thread güvenliği: Durum alanlarını okuyan/değiştiren tüm paket içi metotlar yalnızca
 * {@link FeederMonitor} kilidi tutulurken çağrılır.</p>
 */
public final class Chicken implements Runnable {

    /** Bir saniyelik ilerlemenin sonucu; monitör buna göre kuyrukları günceller. */
    enum Outcome { DEGISIM_YOK, ACIKTI, DOYDU, OLDU }

    /** EDF sırası: önce en yakın mutlak deadline; eşitlikte küçük numara. */
    static final Comparator<Chicken> EDF_ORDER =
            Comparator.<Chicken>comparingInt(c -> c.deadline).thenComparingInt(c -> c.spec.id());

    private final ChickenSpec spec;
    private final FeederMonitor monitor;

    private ChickenState state = ChickenState.TOK;
    private int satietyLeft;          // kalan tokluk (sn)
    private int eaten;                // bu öğünde yenen süre (sn)
    private int hungrySince = -1;     // acıktığı an
    private int deadline = -1;        // mutlak deadline = acıktığı an + S
    private int frozenCountdown;      // yemliğe oturduğu anda kalan süre
    private int meals;                // tamamlanan öğün sayısı
    private int preemptions;          // masadan kovulma sayısı

    Chicken(ChickenSpec spec, FeederMonitor monitor) {
        this.spec = spec;
        this.monitor = monitor;
        this.satietyLeft = spec.t();  // simülasyona tam tok başlar
    }

    /** Thread gövdesi: her yeni saniyeyi bekle, kendi durumunu ilerlet, monitöre bildir. */
    @Override
    public void run() {
        int lastSecond = 0;
        try {
            while (true) {
                lastSecond = monitor.awaitNextSecond(this, lastSecond);
                if (lastSecond < 0) {
                    return;               // simülasyon bitti
                }
                if (!monitor.liveOneSecond(this)) {
                    return;               // tavuk öldü: thread sonlanır, sistem devam eder
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    // ------------------------------------------------------------------
    // Durum geçişleri (monitör kilidi altında çağrılır)
    // ------------------------------------------------------------------

    /**
     * Geçen bir saniyeyi işler.
     *
     * @param now            yeni simülasyon zamanı
     * @param strictDeadline true ise yemek yerken de deadline aşılırsa tavuk ölür
     */
    Outcome advance(int now, boolean strictDeadline) {
        switch (state) {
            case TOK:
                satietyLeft--;
                if (satietyLeft <= 0) {
                    satietyLeft = 0;
                    state = ChickenState.ACIKTI;
                    hungrySince = now;
                    deadline = now + spec.s();
                    return Outcome.ACIKTI;
                }
                break;
            case ACIKTI:
                if (now >= deadline) {
                    state = ChickenState.OLU;
                    return Outcome.OLDU;
                }
                break;
            case YIYOR:
                if (++eaten == spec.c()) {
                    meals++;
                    becomeFull(spec.t());
                    return Outcome.DOYDU;
                }
                if (strictDeadline && now >= deadline) {
                    state = ChickenState.OLU;
                    return Outcome.OLDU;
                }
                break;
            default:
                break;
        }
        return Outcome.DEGISIM_YOK;
    }

    /** Yemliğe oturur. */
    void sit(int now) {
        state = ChickenState.YIYOR;
        eaten = 0;
        frozenCountdown = deadline - now;
    }

    /**
     * Masadan kovulur; yediği yem boşa gitmez.
     * Yeni tokluk = T * (yenen süre / C), en yakın tam saniyeye yuvarlanır.
     *
     * @return kazanılan tokluk süresi (sn)
     */
   int preempt() {
        int partial = earnedSatiety();
        preemptions++;
        becomeFull(partial);
        return partial;
    }

    private void becomeFull(int seconds) {
        eaten = 0;
        if (seconds <= 0) {
            state = ChickenState.ACIKTI;
            satietyLeft = 0;
            hungrySince = -1;
            deadline = -1;
            return;
        }
        state = ChickenState.TOK;
        satietyLeft = seconds;
        hungrySince = -1;
        deadline = -1;
    }
    // ------------------------------------------------------------------
    // Sorgular (monitör kilidi altında çağrılır)
    // ------------------------------------------------------------------

    /** Grafik değeri: +100 tam tok, 0 yeni acıkmış, -100 açlıktan ölüm. */
    double satietyPercent(int now) {
        return switch (state) {
            case TOK -> 100.0 * satietyLeft / spec.t();
            case ACIKTI -> 0.0 - 100.0 * (now - hungrySince) / spec.s();
            case YIYOR -> 100.0 * eaten / spec.c();
            case OLU -> -100.0;
        };
    }

   ChickenSnapshot snapshot(int now, boolean strictDeadline) {
        int countdown = switch (state) {
            case TOK -> spec.s();
            case ACIKTI -> deadline - now;
            case YIYOR -> strictDeadline ? Math.max(0, deadline - now) : frozenCountdown;
            case OLU -> 0;
        };
        int currentSatiety = switch (state) {
            case TOK -> satietyLeft;
            case YIYOR -> earnedSatiety();
            default -> 0;
        };
        return new ChickenSnapshot(spec, state, eaten, currentSatiety,
                countdown, deadline, meals, preemptions);
    }
    ChickenSpec spec() {
        return spec;
    }

    int id() {
        return spec.id();
    }

    int deadline() {
        return deadline;
    }

    int eaten() {
        return eaten;
    }

    boolean isAlive() {
        return state != ChickenState.OLU;
    }

/** Yemlikte o ana kadar kazanılan orantılı tokluk (sn). */
    int earnedSatiety() {
        if (eaten <= 0) {
            return 0;
        }
        return Math.max(1, (int) Math.round(spec.t() * (double) eaten / spec.c()));
    }
    }