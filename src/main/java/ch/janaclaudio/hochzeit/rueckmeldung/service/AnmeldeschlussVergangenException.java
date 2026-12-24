package ch.janaclaudio.hochzeit.rueckmeldung.service;

/** Das Datum ist schon vorbei und wurde nicht bestaetigt. Nichts gespeichert. */
public class AnmeldeschlussVergangenException extends RuntimeException {

    public AnmeldeschlussVergangenException() {
        super("Anmeldeschluss in der Vergangenheit ohne Bestaetigung");
    }
}
