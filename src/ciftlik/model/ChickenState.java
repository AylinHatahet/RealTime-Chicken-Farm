package ciftlik.model;

/** Bir tavuğun bulunabileceği dört durum. */
public enum ChickenState {
    TOK("TOK"),
    ACIKTI("ACIKTI"),
    YIYOR("YİYOR"),
    OLU("ÖLÜ");

    private final String label;

    ChickenState(String label) {
        this.label = label;
    }

    /** Arayüzde gösterilen Türkçe metin. */
    public String label() {
        return label;
    }
}
