package ch.janaclaudio.hochzeit.gaeste.service;

/** Kein Haushalt mit dieser ID. */
public class GastNichtGefundenException extends RuntimeException {

    public GastNichtGefundenException(long id) {
        super("Haushalt " + id + " unbekannt");
    }
}
