package ch.janaclaudio.hochzeit.versand.service;

/**
 * Das Konto bekommt keinen Link: gesperrt, geloescht, (ausser bei „Passwort vergessen“) mit Passwort oder (nur
 * im Massenlauf) schon eingeladen.
 */
public class LinkNichtMoeglichException extends RuntimeException {

    public LinkNichtMoeglichException(String grund) {
        super(grund);
    }
}
