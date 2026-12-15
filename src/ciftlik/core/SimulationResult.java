package ciftlik.core;

import ciftlik.model.ChickenSnapshot;
import ciftlik.model.ChickenState;
import ciftlik.model.SimulationEvent;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

/** Simülasyon sonunda elde edilen kayıtlar. */
public record SimulationResult(List<ChickenSnapshot> chickens, List<SimulationEvent> events,
                               SatietyRecorder recorder) {

    /** Konsola ve dosyaya yazılan özet tablo. */
    public String summary() {
        StringBuilder sb = new StringBuilder(
                "Tavuk | Durum  | Öğün | Kovulma | En düşük doygunluk | Ölüm anı\n");
        for (ChickenSnapshot c : chickens) {
            int id = c.spec().id();
            double min = 100;
            for (int t = 0; t <= recorder.duration(); t++) {
                min = Math.min(min, recorder.value(id, t));
            }
            String death = c.state() == ChickenState.OLU ? "t=" + deathTime(id) : "-";
            sb.append(String.format(Locale.ROOT, "%5d | %-6s | %4d | %7d | %17.1f%% | %s%n",
                    id, c.state().label(), c.meals(), c.preemptions(), min, death));
        }
        return sb.toString();
    }

    /** Tavuğun öldüğü saniye; ölmediyse -1. */
    public int deathTime(int chickenId) {
        return events.stream()
                .filter(e -> e.type() == SimulationEvent.Type.OLDU && e.chickenId() == chickenId)
                .mapToInt(SimulationEvent::time).findFirst().orElse(-1);
    }

    /** Veri (CSV), olay günlüğü ve özet dosyalarını verilen klasöre yazar. */
    public void export(Path directory) throws IOException {
        Files.createDirectories(directory);
        recorder.writeCsv(directory.resolve("doygunluk.csv"));
        Files.write(directory.resolve("olaylar.txt"),
                events.stream().map(SimulationEvent::toString).toList(), StandardCharsets.UTF_8);
        Files.writeString(directory.resolve("ozet.txt"), summary(), StandardCharsets.UTF_8);
    }
}
