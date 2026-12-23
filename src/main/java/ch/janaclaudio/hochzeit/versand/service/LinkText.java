package ch.janaclaudio.hochzeit.versand.service;

/** Text einer Mail mit persoenlichem Link; Anrede, Knopf und Gruss sind bei beiden gleich. */
public enum LinkText {
    /** Die erste Mail an einen Gast. */
    EINLADUNG("mail.link"),
    /** Jede weitere: aeltere Links gelten nicht mehr. */
    NEUER_LINK("mail.neuer-link");

    private final String schluessel;

    LinkText(String schluessel) {
        this.schluessel = schluessel;
    }

    /** Anfang der Message-Keys fuer Betreff, Text und Hinweis. */
    String schluessel() {
        return schluessel;
    }
}
