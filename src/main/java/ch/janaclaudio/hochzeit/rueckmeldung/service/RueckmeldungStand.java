package ch.janaclaudio.hochzeit.rueckmeldung.service;

import ch.janaclaudio.hochzeit.common.Anlass;
import java.util.List;
import java.util.Map;

/**
 * Gespeicherte Rueckmeldung des angemeldeten Kontos, beschraenkt auf seine eigenen Anlaesse.
 *
 * @param anlaesse eigene Anlaesse in Anzeigereihenfolge
 * @param antworten {@code true} Zusage, {@code false} Absage; ohne Eintrag noch keine Antwort
 * @param personen Personen des Haushalts, {@code null} ohne Zusage
 * @param bemerkung {@code null}, wenn leer
 * @param version Version fuer {@link RueckmeldungVerwaltung#speichern}, {@code null} solange nichts gespeichert ist
 */
public record RueckmeldungStand(List<Anlass> anlaesse, Map<Anlass, Boolean> antworten, Integer personen,
        String bemerkung, Long version) {

    /** {@code true}, wenn es zu mindestens einem eigenen Anlass eine Antwort gibt. */
    public boolean beantwortet() {
        return !antworten.isEmpty();
    }
}
