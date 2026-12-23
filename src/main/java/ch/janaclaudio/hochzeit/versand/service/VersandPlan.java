package ch.janaclaudio.hochzeit.versand.service;

import java.time.Duration;

/**
 * Vorschau auf einen Massenlauf aus den konfigurierten Werten.
 *
 * @param minuten geschaetzte Dauer: Pausen zwischen den Etappen plus 1 Sekunde pro Mail, aufgerundet
 * @param tageskontingent hoechstens so viele Mails pro Kalendertag
 * @param restAnFolgetagen ob das Kontingent heute nicht mehr fuer alle reicht
 */
public record VersandPlan(int empfaenger, int etappen, int etappengroesse, long minuten, int tageskontingent,
        boolean restAnFolgetagen) {

    static VersandPlan fuer(int empfaenger, VersandEigenschaften.Takt takt, long heuteGesendet) {
        int etappen = etappen(empfaenger, takt.etappe());
        Duration dauer = takt.pause().multipliedBy(Math.max(0, etappen - 1)).plusSeconds(empfaenger);
        long minuten = dauer.plusMinutes(1).minusNanos(1).toMinutes();
        return new VersandPlan(empfaenger, etappen, takt.etappe(), minuten, takt.tageskontingent(),
                empfaenger > Math.max(0, takt.tageskontingent() - heuteGesendet));
    }

    /** Anzahl Etappen, die letzte darf kleiner sein. */
    static int etappen(int empfaenger, int etappengroesse) {
        return Math.ceilDiv(empfaenger, etappengroesse);
    }
}
