package ch.janaclaudio.hochzeit.gaeste.service;

/** Art einer gesammelten Mail aus der Gaeste-Liste; der Ablauf ist fuer alle gleich ({@link Sammelversand}). */
public enum SammelArt {
    /** Einladung an alle nicht eingeladenen Gaeste (Story 3.6). */
    EINLADUNG,
    /** Neuer Link an alle eingeladenen Gaeste ohne Passwort (Story 3.8). */
    NEUE_LINKS
}
