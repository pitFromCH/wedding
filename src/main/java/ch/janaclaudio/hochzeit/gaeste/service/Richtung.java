package ch.janaclaudio.hochzeit.gaeste.service;

/** Sortierrichtung; {@link #parameter()} ist der Wert von {@code ?richtung=}. */
public enum Richtung {
    AUF("auf"),
    AB("ab");

    private final String parameter;

    Richtung(String parameter) {
        this.parameter = parameter;
    }

    public String parameter() {
        return parameter;
    }

    public Richtung umgekehrt() {
        return this == AUF ? AB : AUF;
    }

    /** Nur {@code ab} ergibt {@link #AB}, alles andere {@link #AUF}. */
    public static Richtung von(String parameter) {
        return AB.parameter.equals(parameter) ? AB : AUF;
    }
}
