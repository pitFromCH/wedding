package ch.janaclaudio.hochzeit.gaeste.service;

import ch.janaclaudio.hochzeit.common.Sprache;
import ch.janaclaudio.hochzeit.versand.service.MailVorschau;
import ch.janaclaudio.hochzeit.versand.service.VersandPlan;
import java.util.List;

/**
 * Vorschau vor dem Einladungsversand.
 *
 * @param gesperrt nicht eingeladene, aber gesperrte Gaeste; sie bekommen keine Einladung
 * @param sprachen alle Sprachen mit ihrer Zahl Empfaenger
 * @param mail Mail in der gewaehlten Sprache, {@code null} ohne Empfaenger
 * @param stand Kennung der Empfaengermenge; der Start gilt nur, wenn sie noch stimmt
 * @param laufAktiv ob schon ein Massenlauf laeuft (dann kein Start)
 * @param gateAktiv ob das Vorschau-Gate Gaeste mit ihrem Link noch aufhaelt
 */
public record EinladungsVorschau(VersandPlan plan, int gesperrt, List<SprachAnzahl> sprachen, MailVorschau mail,
        String stand, boolean laufAktiv, boolean gateAktiv) {

    /** Empfaenger mit dieser Profilsprache. */
    public record SprachAnzahl(Sprache sprache, int anzahl) {
    }

    public int empfaenger() {
        return plan.empfaenger();
    }

    public boolean startbar() {
        return empfaenger() > 0 && !laufAktiv;
    }
}
