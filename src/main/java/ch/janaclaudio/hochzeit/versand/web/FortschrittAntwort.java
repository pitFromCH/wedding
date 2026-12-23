package ch.janaclaudio.hochzeit.versand.web;

import java.util.List;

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
 */
record FortschrittAntwort(long laufId, String typ, boolean laeuft, String etappe, String haupt, String fehler,
        String status, String pause, Long restSekunden, int verarbeitet, int anzahl, List<Kachel> kacheln,
        String ansage) {

    /** Noch nie ein Massenlauf. */
    static final FortschrittAntwort KEIN_LAUF =
            new FortschrittAntwort(0, "", false, "", "", "", "", "", null, 0, 0, List.of(), "");

    /** @param zustand {@code erledigt}, {@code laufend} oder {@code ausstehend} (CSS-Klasse) */
    record Kachel(int nummer, String zustand, String text) {
    }
}
