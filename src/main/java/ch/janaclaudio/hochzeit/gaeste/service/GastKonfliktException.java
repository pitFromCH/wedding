package ch.janaclaudio.hochzeit.gaeste.service;

/** Haushalt oder Konto wurde seit dem Laden des Formulars geaendert. Nichts gespeichert. */
public class GastKonfliktException extends RuntimeException {

    public GastKonfliktException(Throwable ursache) {
        super("Gast wurde inzwischen geaendert", ursache);
    }
}
