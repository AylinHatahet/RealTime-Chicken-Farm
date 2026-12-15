package ciftlik.model;

import java.util.ArrayList;
import java.util.List;

/** Ödevde verilen test veri setleri. */
public enum DataSet {
    /** Ödevin 6. bölümündeki zorlu veri seti. */
    ORIJINAL("Orijinal veri seti", "orijinal"),
    /** Tavuk0 S=10, Tavuk2 S=11, Tavuk8 S=12 yapılmış hali. */
    DEGISTIRILMIS("Değiştirilmiş (S0=10, S2=11, S8=12)", "degistirilmis");

    private final String title;
    private final String key;

    DataSet(String title, String key) {
        this.title = title;
        this.key = key;
    }

    /** Komut satırında ve klasör adında kullanılan kısa ad. */
    public String key() {
        return key;
    }

    public List<ChickenSpec> specs() {
        // Her satır: {C, T, S}
        int[][] values = {
            {14, 5, 6}, {6,  5, 4}, {12, 6, 7}, {5,  5, 3}, {15, 4, 6},
            {7,  6, 4}, {10, 4, 3}, {4,  4, 3}, {12, 5, 5}, {7,  5, 4}
        };
        
        List<ChickenSpec> specs = new ArrayList<>();
        for (int i = 0; i < values.length; i++) {
            specs.add(new ChickenSpec(i, values[i][0], values[i][1], values[i][2]));
        }
        return List.copyOf(specs);
    }

    @Override
    public String toString() {
        return title;
    }
}
