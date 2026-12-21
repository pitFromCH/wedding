package ch.janaclaudio.hochzeit.versand.service;

/** Das Konto ist gesperrt, geloescht oder hat schon ein Passwort; es bekommt keinen Link. */
public class LinkNichtMoeglichException extends RuntimeException {

    public LinkNichtMoeglichException(String grund) {
        super(grund);
    }
}
