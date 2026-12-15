package ciftlik.model;

/** Simülasyonda gerçekleşen bir olay (kayıt ve rapor için). */
public record SimulationEvent(int time, Type type, int chickenId, String message) {

    public enum Type { ACIKTI, OTURDU, KOVULDU, DOYDU, OLDU }

    @Override
    public String toString() {
        return String.format("t=%2d | %-7s | Tavuk %d | %s", time, type, chickenId, message);
    }
}
