package ch.janaclaudio.hochzeit.gaeste.service;

import java.util.Arrays;

/** Filter-Tabs der Gaeste-Liste; {@link #parameter()} ist der Wert von {@code ?filter=}. */
public enum GaesteFilter {
    ALLE("alle"),
    NICHT_EINGELADEN("nicht-eingeladen"),
    /** Link offen oder abgelaufen, also eingeladen, aber noch ohne Passwort. */
    LINK_OFFEN("link-offen"),
    GESPERRT("gesperrt");

    private final String parameter;

    GaesteFilter(String parameter) {
        this.parameter = parameter;
    }

    public String parameter() {
        return parameter;
    }

    /** Unbekannte oder fehlende Werte ergeben {@link #ALLE}. */
    public static GaesteFilter von(String parameter) {
        return Arrays.stream(values()).filter(f -> f.parameter.equals(parameter)).findFirst().orElse(ALLE);
    }
}
