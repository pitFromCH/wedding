package ch.janaclaudio.hochzeit.gaeste.service;

import java.util.Arrays;

/** Sortierbare Spalten der Gaeste-Liste; {@link #parameter()} ist der Wert von {@code ?sort=}. */
public enum Sortierung {
    HAUSHALT("haushalt"),
    EMAIL("email"),
    SPRACHE("sprache"),
    EINLADUNG("einladung");

    private final String parameter;

    Sortierung(String parameter) {
        this.parameter = parameter;
    }

    public String parameter() {
        return parameter;
    }

    /** Unbekannte oder fehlende Werte ergeben {@link #HAUSHALT}. */
    public static Sortierung von(String parameter) {
        return Arrays.stream(values()).filter(s -> s.parameter.equals(parameter)).findFirst().orElse(HAUSHALT);
    }
}
