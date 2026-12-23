package ch.janaclaudio.hochzeit.versand.service;

import java.time.Duration;
import java.util.List;

/**
 * Stand eines Massenlaufs, gelesen aus Lauf und Auftraegen.
 *
 * @param typ Name der Art des Laufs, z. B. {@code EINLADUNG}
 * @param verarbeitet wie viele Mails an der Reihe waren (gesendet, fehlgeschlagen oder gerade erneut in Versand)
 * @param etappe zuletzt freigegebene Etappe, ab 1
 * @param restPause bis zum fruehesten Start der naechsten Etappe, nur bei {@link Zustand#PAUSE}, sonst null Sekunden
 * @param tageskontingent hoechstens so viele Mails pro Kalendertag
 * @param fehler fehlgeschlagene Mails in der Reihenfolge des Laufs
 * @param offeneMails wie viele Mails des Laufs noch nicht begonnen sind
 * @param offeneEmpfaenger wer nach einem abgebrochenen Lauf oder einem mit Fehlern noch eine Mail dieser Art
 *        braeuchte: bei Einladungen auch seit dem Start neu Dazugekommene, bei neuen Links nur Empfaenger dieses
 *        Laufs; sonst 0
 */
public record Fortschritt(long laufId, String typ, Zustand zustand, int anzahl, int gesendet, int verarbeitet,
        int etappe, List<EtappenZustand> etappen, Duration restPause, int tageskontingent, List<Fehler> fehler,
        int offeneMails, int offeneEmpfaenger) {

    /** Was der Lauf gerade macht. */
    public enum Zustand {
        /** Die freigegebene Etappe wird gesendet. */
        LAEUFT,
        /** Zwischen zwei Etappen. */
        PAUSE,
        /** Tageskontingent erreicht, weiter um Mitternacht (Europe/Zurich). */
        KONTINGENT,
        /** Abgebrochen, aber die begonnene Mail geht noch hinaus. */
        WIRD_ABGEBROCHEN,
        /** Alle Auftraege verarbeitet. */
        FERTIG,
        /** Vor dem Ende abgebrochen. */
        ABGEBROCHEN
    }

    /** Zustand einer Etappe, Reihenfolge wie im Lauf. */
    public enum EtappenZustand {
        ERLEDIGT,
        LAUFEND,
        AUSSTEHEND,
        /** Nicht fertig geworden, weil der Lauf abgebrochen wurde. */
        ABGEBROCHEN
    }

    /**
     * Eine fehlgeschlagene Mail.
     *
     * @param gast aktuelle Daten, {@code null} bei einem geloeschten Gast
     */
    public record Fehler(long auftragId, LaufGast gast, Fehlergrund grund) {

        /** Ob „Erneut senden“ moeglich ist. */
        public boolean erneutMoeglich() {
            return gast != null && gast.hindernis() == null;
        }
    }

    public int fehlgeschlagen() {
        return fehler.size();
    }

    public boolean laeuft() {
        return zustand != Zustand.FERTIG && zustand != Zustand.ABGEBROCHEN;
    }

    /** Ob „Versand abbrechen“ noch etwas aufhaelt. */
    public boolean abbrechbar() {
        return laeuft() && offeneMails > 0;
    }
}
