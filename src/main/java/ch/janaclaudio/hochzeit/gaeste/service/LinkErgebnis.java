package ch.janaclaudio.hochzeit.gaeste.service;

/** Ausgang von {@link GaesteVerwaltung#neuenLinkSenden(long)}. */
public enum LinkErgebnis {
    /** Mail ist raus. */
    GESENDET,
    /** SMTP oder Link-Erzeugung ist gescheitert; aeltere Links bleiben gueltig. */
    FEHLGESCHLAGEN,
    /** Der Ausgang steht nach der Wartezeit noch nicht fest; die Mail ist noch unterwegs. */
    NOCH_UNTERWEGS,
    /** Gesperrte Gaeste bekommen keinen Link; nichts wurde gesendet. */
    GESPERRT,
    /** Der Gast hat schon ein Passwort; nichts wurde gesendet. */
    PASSWORT_GESETZT
}
