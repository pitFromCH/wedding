package ch.janaclaudio.hochzeit.gaeste.service;

/** Seit der Vorschau kam ein Empfaenger dazu, fiel weg oder bekam schon einen neuen Link; der Versand startet nicht. */
public class EmpfaengerGeaendertException extends RuntimeException {

    public EmpfaengerGeaendertException() {
        super("Empfaenger seit der Vorschau geaendert");
    }
}
