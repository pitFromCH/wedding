package ch.janaclaudio.hochzeit.rueckmeldung.service;

import ch.janaclaudio.hochzeit.common.Anlass;
import java.util.Map;

/**
 * Neue Antwort eines Kontos, noch ungeprueft.
 *
 * @param antworten {@code true} Zusage, {@code false} Absage; Anlaesse ohne eigene Rolle werden ignoriert
 * @param personen Personen des Haushalts, {@code null} wenn nicht oder ungueltig angegeben
 * @param bemerkung freier Text, darf {@code null} sein
 * @param version Version aus {@link RueckmeldungStand}, {@code null} fuer die erste Antwort
 */
public record RueckmeldungEingabe(Map<Anlass, Boolean> antworten, Integer personen, String bemerkung, Long version) {
}
