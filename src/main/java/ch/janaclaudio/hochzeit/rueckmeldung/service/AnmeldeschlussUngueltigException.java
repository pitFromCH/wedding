package ch.janaclaudio.hochzeit.rueckmeldung.service;

/** Das Datum liegt ausserhalb des erlaubten Bereichs. Nichts gespeichert. */
public class AnmeldeschlussUngueltigException extends RuntimeException {

    public AnmeldeschlussUngueltigException() {
        super("Anmeldeschluss ausserhalb des erlaubten Bereichs");
    }
}
