package ch.janaclaudio.hochzeit.versand.service;

import java.time.Duration;
import java.util.List;

/**
 * Stand eines Massenlaufs, gelesen aus Lauf und Auftraegen.
 *
 * @param typ Name der Art des Laufs, z. B. {@code EINLADUNG}
 * @param etappe zuletzt freigegebene Etappe, ab 1
 * @param restPause bis zum fruehesten Start der naechsten Etappe, nur bei {@link Zustand#PAUSE}, sonst null Sekunden
 * @param tageskontingent hoechstens so viele Mails pro Kalendertag
 */
public record Fortschritt(long laufId, String typ, Zustand zustand, int anzahl, int gesendet, int fehlgeschlagen,
        int etappe, List<EtappenZustand> etappen, Duration restPause, int tageskontingent) {

    /** Was der Lauf gerade macht. */
    public enum Zustand {
        /** Die freigegebene Etappe wird gesendet. */
        LAEUFT,
        /** Zwischen zwei Etappen. */
        PAUSE,
        /** Tageskontingent erreicht, weiter um Mitternacht (Europe/Zurich). */
        KONTINGENT,
        /** Alle Auftraege verarbeitet. */
        FERTIG
    }

    /** Zustand einer Etappe, Reihenfolge wie im Lauf. */
    public enum EtappenZustand {
        ERLEDIGT,
        LAUFEND,
        AUSSTEHEND
    }

    /** Gesendet oder fehlgeschlagen. */
    public int verarbeitet() {
        return gesendet + fehlgeschlagen;
    }

    public boolean laeuft() {
        return zustand != Zustand.FERTIG;
    }
}
