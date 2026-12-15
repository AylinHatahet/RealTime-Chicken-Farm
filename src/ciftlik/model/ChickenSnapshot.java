package ciftlik.model;

/**
 * Bir tavuğun belirli bir saniyedeki değişmez (immutable) görüntüsü.
 * Arayüz thread'i canlı nesneler yerine bu kopyaları okur; böylece yarış durumu oluşmaz.
 *
 * @param eaten       bu öğünde yenen süre (sn)
 * @param satietyLeft kalan tokluk süresi (sn)
 * @param countdown   ölüm eşiği geri sayımı (sn)
 * @param deadline    mutlak deadline (simülasyon saniyesi), aç/yiyor değilse -1
 */
public record ChickenSnapshot(ChickenSpec spec, ChickenState state, int eaten, int satietyLeft,
                              int countdown, int deadline, int meals, int preemptions) {
}
