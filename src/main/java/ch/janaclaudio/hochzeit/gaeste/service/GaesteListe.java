package ch.janaclaudio.hochzeit.gaeste.service;

import java.util.List;

/**
 * Ergebnis der Gaeste-Liste: gefilterte, gesuchte und sortierte Gaeste sowie die Trefferzahlen
 * je Filter (ohne Suche).
 */
public record GaesteListe(List<GastAnsicht> gaeste, long alle, long nichtEingeladen, long linkOffen,
        long gesperrt) {

    /** Trefferzahl des Filter-Tabs. */
    public long anzahl(GaesteFilter filter) {
        return switch (filter) {
            case ALLE -> alle;
            case NICHT_EINGELADEN -> nichtEingeladen;
            case LINK_OFFEN -> linkOffen;
            case GESPERRT -> gesperrt;
        };
    }
}
