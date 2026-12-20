package ch.janaclaudio.hochzeit.gaeste.service;

/** Die E-Mail gehoert schon einem anderen Konto (ohne Gross-/Kleinschreibung). Nichts gespeichert. */
public class EmailVergebenException extends RuntimeException {

    public EmailVergebenException() {
        super("E-Mail bereits vergeben");
    }
}
