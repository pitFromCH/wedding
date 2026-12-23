package ch.janaclaudio.hochzeit.versand.service;

import java.util.Objects;

/**
 * Empfaenger eines Massenlaufs; Adresse, Sprache und Token entstehen erst beim Versand.
 *
 * @param vorname fuer die Anrede, wird nach dem Versand geleert
 */
public record Empfaenger(long kontoId, String vorname) {

    public Empfaenger {
        Objects.requireNonNull(vorname, "vorname");
    }

    @Override
    public String toString() {
        return "Empfaenger[kontoId=" + kontoId + "]";
    }
}
