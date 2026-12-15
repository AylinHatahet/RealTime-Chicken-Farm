package ciftlik.gui;

import ciftlik.model.ChickenState;

import java.awt.Color;

/** Arayüz ve grafikte kullanılan renkler. */
final class Theme {

    /** 10 tavuk için 10 farklı çizgi rengi. */
    static final Color[] LINE_COLORS = {
        new Color(0x1F77B4), new Color(0xFF7F0E), new Color(0x2CA02C), new Color(0xD62728),
        new Color(0x9467BD), new Color(0x8C564B), new Color(0xE377C2), new Color(0x000000),
        new Color(0xBCBD22), new Color(0x17BECF)
    };

    private Theme() {
    }

    /** Durumlara göre panel arka plan rengi. */
    static Color background(ChickenState state) {
        return switch (state) {
            case TOK -> new Color(0xBBDEFB);     // mavi
            case YIYOR -> new Color(0xA5D6A7);   // yeşil
            case ACIKTI -> new Color(0xFFCC80);  // turuncu
            case OLU -> new Color(0x616161);     // koyu gri
        };
    }

    static Color foreground(ChickenState state) {
        return state == ChickenState.OLU ? Color.WHITE : new Color(0x1B1B1B);
    }
}
