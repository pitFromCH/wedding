package ch.janaclaudio.hochzeit.versand.service;

/** Ausgang eines sofortigen Versands. */
public enum Ausgang {
    GESENDET,
    FEHLGESCHLAGEN,
    /** Nach der Wartezeit noch offen oder in Versand; die Mail geht noch hinaus oder schlaegt noch fehl. */
    OFFEN
}
