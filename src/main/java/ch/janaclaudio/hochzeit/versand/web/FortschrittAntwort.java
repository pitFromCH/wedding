package ch.janaclaudio.hochzeit.versand.web;

import java.util.List;
import java.util.Objects;

/**
 * Fortschritt mit fertigen Texten, fuer die Seite und als JSON fuer {@code js/versand-fortschritt.js}.
 *
 * @param laeuft ob die Seite weiter nachladen soll
 * @param etappe „Etappe x von y“
 * @param haupt „n von m gesendet“, am Ende das Ergebnis
 * @param fehler „n fehlgeschlagen“ waehrend des Laufs, sonst leer
 * @param status was der Lauf gerade macht; in der Pause leer (dafuer {@code pause})
 * @param pause „naechste Etappe in m:ss“, sonst leer
 * @param restSekunden bis zur naechsten Etappe, {@code null} ausserhalb der Pause
 * @param ansage Text fuer Screenreader, ohne Countdown
 * @param abbrechbar ob „Versand abbrechen“ noch etwas aufhaelt
 * @param offene „An die offenen n Empfaenger senden“, leer waehrend des Laufs und wenn niemand mehr offen ist
 * @param offenePfad Vorschau dazu, ohne Kontextpfad (nur fuer die Seite)
 * @param fehlerTitel „Fehlgeschlagen (n)“, leer ohne Fehler
 */
record FortschrittAntwort(long laufId, String typ, boolean laeuft, String etappe, String haupt, String fehler,
        String status, String pause, Long restSekunden, int verarbeitet, int anzahl, List<Kachel> kacheln,
        String ansage, boolean abbrechbar, String offene, String offenePfad,
        String fehlerTitel, List<Fehler> fehlerliste) {

    /** Noch nie ein Massenlauf. */
    static final FortschrittAntwort KEIN_LAUF =
            new FortschrittAntwort(0, "", false, "", "", "", "", "", null, 0, 0, List.of(), "", false,
                    "", "", "", List.of());

    /** Leerer Eintrag mit allen Aktionen: Vorlage fuer Eintraege, die das Skript ergaenzt. */
    public Fehler vorlage() {
        return new Fehler(0, 0L, "", "", "", true);
    }

    /** @param zustand {@code erledigt}, {@code laufend}, {@code ausstehend} oder {@code abgebrochen} (CSS-Klasse) */
    record Kachel(int nummer, String zustand, String text) {
    }

    /**
     * Eine fehlgeschlagene Mail.
     *
     * @param id Auftrag
     * @param stand aendert sich mit jeder sichtbaren Aenderung; das Skript ersetzt nur dann den Eintrag
     * @param haushaltId fuer „E-Mail korrigieren“, {@code null} bei einem geloeschten Gast (dann ohne Aktionen)
     * @param erneut ob „Erneut senden“ moeglich ist
     */
    record Fehler(long id, String stand, Long haushaltId, String name, String email, String grund, boolean erneut) {

        Fehler(long id, Long haushaltId, String name, String email, String grund, boolean erneut) {
            this(id, Integer.toHexString(Objects.hash(haushaltId, name, email, grund, erneut)), haushaltId, name,
                    email, grund, erneut);
        }
    }
}
