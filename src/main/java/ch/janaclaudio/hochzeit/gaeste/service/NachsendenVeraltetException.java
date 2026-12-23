package ch.janaclaudio.hochzeit.gaeste.service;

/** Der Lauf, dessen offene Empfaenger gemeint sind, ist unbekannt oder nicht mehr der neueste. */
public class NachsendenVeraltetException extends RuntimeException {

    public NachsendenVeraltetException() {
        super("Nachsenden veraltet");
    }
}
