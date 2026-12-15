package ciftlik.core;

import ciftlik.model.ChickenSpec;

import java.util.ArrayList;
import java.util.List;

/** Tavuk thread'lerini ve saat thread'ini yöneten sınıf. */
public final class Simulation {

    /** Ödevde istenen simülasyon süresi (sn). */
    public static final int DURATION_SECONDS = 90;

    private final FeederMonitor monitor;
    private final SimulationListener listener;
    private final long tickMillis;
    private final Thread clock;

    /**
     * @param tickMillis     bir simülasyon saniyesinin gerçek süresi (1000 = gerçek zaman,
     *                       0 = bekleme yapmadan hızlı test)
     * @param strictDeadline true ise yemek yerken de deadline aşımı öldürür
     */
    public Simulation(List<ChickenSpec> specs, long tickMillis, boolean strictDeadline,
                      SimulationListener listener) {
        this.monitor = new FeederMonitor(specs, DURATION_SECONDS, strictDeadline);
        this.listener = listener;
        this.tickMillis = tickMillis;
        this.clock = new Thread(this::runClock, "Saat");
    }

    public void start() {
        clock.start();
    }

    public void await() throws InterruptedException {
        clock.join();
    }

    private void runClock() {
        List<Thread> threads = new ArrayList<>();
        for (Chicken chicken : monitor.chickens()) {
            Thread thread = new Thread(chicken, chicken.spec().name());
            threads.add(thread);
            thread.start();           // her tavuk bağımsız bir thread
        }
        try {
            listener.onSecond(monitor.initialSnapshot());
            long start = System.nanoTime();
            for (int second = 1; second <= DURATION_SECONDS; second++) {
                sleepUntil(start + second * tickMillis * 1_000_000L);
                listener.onSecond(monitor.runSecond());
            }
            listener.onFinished(monitor.result());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();   // kesintiye uğradı
        } finally {
            monitor.shutdown();
            joinAll(threads);
        }
    }

    /** Mutlak zamana göre uyur; işlem süreleri birikip kaymaya (drift) yol açmaz. */
    private void sleepUntil(long targetNanos) throws InterruptedException {
        long remaining = targetNanos - System.nanoTime();
        if (tickMillis > 0 && remaining > 0) {
            Thread.sleep(remaining / 1_000_000L, (int) (remaining % 1_000_000L));
        }
    }

    private static void joinAll(List<Thread> threads) {
        boolean interrupted = Thread.interrupted();
        for (Thread t : threads) {
            try {
                t.join();
            } catch (InterruptedException e) {
                interrupted = true;
            }
        }
        if (interrupted) {
            Thread.currentThread().interrupt();
        }
    }
}
