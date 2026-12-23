package ch.janaclaudio.hochzeit.gaeste.web;

/**
 * Wohin es nach dem Formular „Gast bearbeiten“ geht. Im Request steht nur die feste Kennung ({@code zurueck}), nie
 * eine Adresse; unbekannte Werte fuehren zur Liste.
 */
public enum Ruecksprung {
    LISTE("liste", ListenLinks.PFAD),
    /** Fortschritt des Massenversands („E-Mail korrigieren“). */
    VERSAND("versand", "/admin/versand");

    private final String kennung;
    private final String pfad;

    Ruecksprung(String kennung, String pfad) {
        this.kennung = kennung;
        this.pfad = pfad;
    }

    static Ruecksprung von(String kennung) {
        return VERSAND.kennung.equals(kennung) ? VERSAND : LISTE;
    }

    public String kennung() {
        return kennung;
    }

    /** Pfad ohne Kontextpfad. */
    public String pfad() {
        return pfad;
    }
}
