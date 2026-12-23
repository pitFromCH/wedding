package ch.janaclaudio.hochzeit.versand.repository;

/** Art eines Massenlaufs, persistiert als Name. Spaetere Stories ergaenzen weitere Typen. */
public enum LaufTyp {
    /** Persoenliche Links an alle noch nicht eingeladenen Gaeste (Story 3.6). */
    EINLADUNG,
    /** Neue Links an eingeladene Gaeste ohne Passwort (Story 3.8). */
    NEUE_LINKS
}
