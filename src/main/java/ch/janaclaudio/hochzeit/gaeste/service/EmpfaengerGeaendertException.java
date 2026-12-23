package ch.janaclaudio.hochzeit.gaeste.service;

/** Seit der Vorschau kam ein Empfaenger dazu oder fiel weg; der Versand startet nicht. */
public class EmpfaengerGeaendertException extends RuntimeException {

    public EmpfaengerGeaendertException() {
        super("Empfaenger seit der Vorschau geaendert");
    }
}
