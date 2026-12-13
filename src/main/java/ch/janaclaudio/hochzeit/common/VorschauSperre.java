package ch.janaclaudio.hochzeit.common;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Drosselung der Vorschau-Logins im Arbeitsspeicher (eine Instanz): pro Client-Adresse nach
 * {@value #MAX_PRO_ADRESSE} Fehlversuchen innerhalb von 15 Minuten fuer 15 Minuten gesperrt;
 * zusaetzlich global hoechstens {@value #MAX_GLOBAL} Fehlversuche pro 15 Minuten. Solange
 * gesperrt, wird das Passwort nicht geprueft und kein Fehlversuch gezaehlt, damit der Speicher
 * begrenzt bleibt. Beginn einer Sperre wird als WARN geloggt (ohne Adresse).
 */
public class VorschauSperre {

    private static final Logger LOG = LoggerFactory.getLogger(VorschauSperre.class);

    static final int MAX_PRO_ADRESSE = 5;
    static final int MAX_GLOBAL = 50;
    static final Duration FENSTER = Duration.ofMinutes(15);

    private final Clock uhr;
    private final Map<String, Eintrag> adressen = new HashMap<>();
    private final Deque<Instant> global = new ArrayDeque<>();

    VorschauSperre(Clock uhr) {
        this.uhr = uhr;
    }

    /** Fehlversuche einer Adresse seit {@code beginn}; {@code gesperrtBis} nach dem letzten erlaubten. */
    private static final class Eintrag {
        private int fehler;
        private Instant beginn;
        private Instant gesperrtBis;
    }

    /**
     * Prueft und zaehlt in einem Schritt (parallele Anfragen koennen die Grenze nicht umgehen):
     * {@code false}, wenn diese Adresse oder global gerade gesperrt ist (dann nichts zaehlen und
     * das Passwort nicht pruefen); sonst wird der Versuch vorab als Fehlversuch gezaehlt und
     * {@code true} geliefert. Ein richtiges Passwort meldet danach {@link #erfolg(String)}.
     */
    synchronized boolean versuch(String adresse) {
        Instant jetzt = uhr.instant();
        aufraeumen(jetzt);
        Eintrag eintrag = adressen.get(adresse);
        boolean adresseGesperrt = eintrag != null && eintrag.gesperrtBis != null;
        if (global.size() >= MAX_GLOBAL || adresseGesperrt) {
            return false;
        }
        global.addLast(jetzt);
        if (global.size() == MAX_GLOBAL) {
            LOG.warn("Vorschau-Login global gesperrt: {} Fehlversuche in {} Minuten", MAX_GLOBAL,
                    FENSTER.toMinutes());
        }
        eintrag = adressen.computeIfAbsent(adresse, a -> new Eintrag());
        if (eintrag.beginn == null) {
            eintrag.beginn = jetzt;
        }
        eintrag.fehler++;
        if (eintrag.fehler >= MAX_PRO_ADRESSE) {
            eintrag.gesperrtBis = jetzt.plus(FENSTER);
            LOG.warn("Vorschau-Login fuer eine Adresse gesperrt: {} Versuche, Sperre {} Minuten", MAX_PRO_ADRESSE,
                    FENSTER.toMinutes());
        }
        return true;
    }

    /** Richtiges Passwort: vorab gezaehlten Versuch zuruecknehmen, Zaehler der Adresse zuruecksetzen. */
    synchronized void erfolg(String adresse) {
        if (!global.isEmpty()) {
            global.removeLast();
        }
        adressen.remove(adresse);
    }

    /** Alles vergessen (Tests mit gemeinsamem Kontext). */
    synchronized void zuruecksetzen() {
        adressen.clear();
        global.clear();
    }

    private void aufraeumen(Instant jetzt) {
        Instant grenze = jetzt.minus(FENSTER);
        while (!global.isEmpty() && !global.peekFirst().isAfter(grenze)) {
            global.removeFirst();
        }
        adressen.values().removeIf(e -> e.gesperrtBis != null
                ? !jetzt.isBefore(e.gesperrtBis)
                : !e.beginn.isAfter(grenze));
    }
}
