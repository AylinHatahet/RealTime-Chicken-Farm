package ciftlik.model;

/**
 * Bir tavuğun değişmeyen zaman parametreleri (saniye).
 *
 * @param id tavuk numarası
 * @param c  Ci - tam doyma süresi
 * @param t  Ti - tam tok kalma süresi
 * @param s  Si - açlık dayanma süresi (göreli deadline)
 */
public record ChickenSpec(int id, int c, int t, int s) {
    public ChickenSpec {
        if (c <= 0 || t <= 0 || s <= 0) {
            throw new IllegalArgumentException("C, T ve S pozitif olmalıdır");
        }
    }

    public String name() {
        return "Tavuk " + id;
    }
}
