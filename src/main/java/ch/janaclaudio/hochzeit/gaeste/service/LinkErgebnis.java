package ch.janaclaudio.hochzeit.gaeste.service;

/** Ausgang von {@link GaesteVerwaltung#neuenLinkSenden(long)}. */
public enum LinkErgebnis {
    /** Mail ist raus. */
    GESENDET,
    /** SMTP oder Link-Erzeugung ist gescheitert; aeltere Links bleiben gueltig. */
    FEHLGESCHLAGEN,
    /** Gesperrte Gaeste bekommen keinen Link; nichts wurde gesendet. */
    GESPERRT,
    /** Der Gast hat schon ein Passwort; nichts wurde gesendet. */
    PASSWORT_GESETZT
}
