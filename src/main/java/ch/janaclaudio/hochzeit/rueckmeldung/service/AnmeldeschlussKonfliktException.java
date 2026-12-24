package ch.janaclaudio.hochzeit.rueckmeldung.service;

/** Der Anmeldeschluss wurde seit dem Laden des Formulars geaendert. Nichts gespeichert. */
public class AnmeldeschlussKonfliktException extends RuntimeException {

    public AnmeldeschlussKonfliktException(Throwable ursache) {
        super("Anmeldeschluss wurde inzwischen geaendert", ursache);
    }
}
