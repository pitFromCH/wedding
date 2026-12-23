package ch.janaclaudio.hochzeit.versand.service;

/**
 * Das Konto bekommt keinen Link: gesperrt, geloescht, (ausser bei „Passwort vergessen“) mit Passwort oder (nur
 * im Massenlauf) schon eingeladen bzw. inzwischen mit neuerem Link.
 */
public class LinkNichtMoeglichException extends RuntimeException {

    /** Feste Gruende; stehen so am Auftrag und werden ueber {@link Fehlergrund} angezeigt. */
    public static final String UNBEKANNT = "Konto unbekannt";
    public static final String GESPERRT = "Konto gesperrt";
    public static final String PASSWORT_GESETZT = "Passwort gesetzt";
    public static final String SCHON_EINGELADEN = "Schon eingeladen";
    public static final String NEUERER_LINK = "Neuerer Link";

    public LinkNichtMoeglichException(String grund) {
        super(grund);
    }
}
