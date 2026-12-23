package ch.janaclaudio.hochzeit.versand.service;

/**
 * Ausgang von {@link Massenversand#erneutSenden(long)}.
 *
 * @param typ Name der Art des Laufs, z. B. {@code EINLADUNG}; {@code null}, wenn es den Auftrag nicht gibt
 * @param anzeigename „Vorname Name“, {@code null} bei einem geloeschten Gast
 * @param grund warum nichts hinausging, nur bei {@link Art#NICHT_GESENDET}, sonst {@code null}
 */
public record ErneutErgebnis(Art art, String typ, String anzeigename, Fehlergrund grund) {

    /** Was mit der Mail passiert ist. */
    public enum Art {
        GESENDET,
        /** Der Ausgang steht nach der Wartezeit noch nicht fest. */
        NOCH_UNTERWEGS,
        /** Der Auftrag steht im laufenden Lauf noch an; nichts zusaetzlich gesendet. */
        IM_LAUF,
        NICHT_GESENDET
    }

    static ErneutErgebnis nichtGesendet(String typ, String anzeigename, Fehlergrund grund) {
        return new ErneutErgebnis(Art.NICHT_GESENDET, typ, anzeigename, grund);
    }

    public boolean gesendet() {
        return art == Art.GESENDET;
    }

    @Override
    public String toString() {
        return "ErneutErgebnis[art=" + art + ", typ=" + typ + ", grund=" + grund + "]";
    }
}
