package ch.janaclaudio.hochzeit.versand.service;

/** Das Konto bekommt keinen Link: gesperrt, geloescht oder (ausser bei „Passwort vergessen“) mit Passwort. */
public class LinkNichtMoeglichException extends RuntimeException {

    public LinkNichtMoeglichException(String grund) {
        super(grund);
    }
}
