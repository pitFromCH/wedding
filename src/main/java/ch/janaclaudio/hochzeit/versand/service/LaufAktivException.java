package ch.janaclaudio.hochzeit.versand.service;

/** Es laeuft schon ein Massenlauf; ein zweiter startet nicht. */
public class LaufAktivException extends RuntimeException {

    public LaufAktivException() {
        super("Es laeuft schon ein Massenlauf");
    }
}
