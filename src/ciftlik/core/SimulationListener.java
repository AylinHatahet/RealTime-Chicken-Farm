package ciftlik.core;

import ciftlik.model.Snapshot;

/** Simülasyon çekirdeğini arayüzden ayıran gözlemci (Observer) arayüzü. */
public interface SimulationListener {

    /** Her saniye bir kez, saat thread'inden çağrılır. */
    void onSecond(Snapshot snapshot);

    /** Süre dolduğunda bir kez çağrılır. */
    void onFinished(SimulationResult result);
}
