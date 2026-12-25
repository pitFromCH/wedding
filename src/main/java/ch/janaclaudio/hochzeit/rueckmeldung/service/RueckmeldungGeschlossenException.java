package ch.janaclaudio.hochzeit.rueckmeldung.service;

/** Der Anmeldeschluss ist vorbei. Nichts gespeichert. */
public class RueckmeldungGeschlossenException extends RuntimeException {

    public RueckmeldungGeschlossenException() {
        super("Anmeldeschluss ist vorbei");
    }
}
