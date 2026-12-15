package ciftlik.core;

import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

/** Her tavuğun saniyelik doygunluk-açlık yüzdesini saklar (-100 .. +100). */
public final class SatietyRecorder {

    private final double[][] values;   // [tavuk][saniye]

    SatietyRecorder(int chickenCount, int duration) {
        values = new double[chickenCount][duration + 1];
    }

    void record(int second, int chickenId, double percent) {
        values[chickenId][second] = percent;
    }

    public double value(int chickenId, int second) {
        return values[chickenId][second];
    }

    public int chickenCount() {
        return values.length;
    }

    public int duration() {
        return values[0].length - 1;
    }

    /** Kaydı CSV olarak yazar (satır: saniye, sütun: tavuk). */
    public void writeCsv(Path file) throws IOException {
        try (PrintWriter out = new PrintWriter(Files.newBufferedWriter(file, StandardCharsets.UTF_8))) {
            out.print("saniye");
            for (int i = 0; i < chickenCount(); i++) {
                out.print(",tavuk" + i);
            }
            out.println();
            for (int t = 0; t <= duration(); t++) {
                out.print(t);
                for (int i = 0; i < chickenCount(); i++) {
                    out.printf(Locale.ROOT, ",%.1f", values[i][t]);
                }
                out.println();
            }
        }
    }
}
