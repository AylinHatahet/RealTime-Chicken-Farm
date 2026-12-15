package ciftlik.model;

import java.util.List;

/**
 * Sistemin bir saniyelik tam görüntüsü.
 *
 * @param eating yemlikteki tavukların numaraları
 * @param queue  EDF sırasına göre bekleme kuyruğu
 * @param events bu saniyede oluşan olaylar
 */
public record Snapshot(int time, List<ChickenSnapshot> chickens, List<Integer> eating,
                       List<Integer> queue, List<SimulationEvent> events) {
}
