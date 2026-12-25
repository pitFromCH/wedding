package ch.janaclaudio.hochzeit.rueckmeldung.service;

/** Die Rueckmeldung wurde seit dem Laden des Formulars geaendert. Nichts gespeichert. */
public class RueckmeldungKonfliktException extends RuntimeException {

    public RueckmeldungKonfliktException(Throwable ursache) {
        super("Rueckmeldung wurde inzwischen geaendert", ursache);
    }
}
