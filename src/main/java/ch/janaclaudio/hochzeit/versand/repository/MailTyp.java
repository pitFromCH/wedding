package ch.janaclaudio.hochzeit.versand.repository;

/** Art einer Mail, persistiert als Name. Spaetere Stories ergaenzen weitere Typen. */
public enum MailTyp {
    /**
     * Persoenlicher Link zum Passwort-Setzen; Token, Adresse und Sprache liefert zugang beim Versand. In einem
     * Lauf immer die Einladung; einzeln die Einladung oder, nach einem frueheren Link, der Text „Neuer Link“.
     */
    MAGIC_LINK,
    /**
     * Neuer Link aus einem Lauf {@link LaufTyp#NEUE_LINKS} (Story 3.8): wie {@link #MAGIC_LINK}, aber mit dem Text
     * „Neuer Link“ und nur, wenn das Konto seit dem Start des Laufs keinen anderen Link bekam.
     */
    NEUER_LINK,
    /**
     * Link zum Zuruecksetzen, vom Kontoinhaber (Story 3.5) oder vom Administrator ausgeloest: wie
     * {@link #MAGIC_LINK}, aber auch fuer Konten mit Passwort, mit eigenem Text und ohne Vornamen.
     */
    PASSWORT_VERGESSEN,
    /**
     * Einladung zur Ansicht an den Administrator (Story 3.6): Adresse, Sprache und Anrede stehen im Auftrag,
     * der Knopf fuehrt auf die Homepage, ein Token entsteht nie.
     */
    TESTMAIL,
    /** Wie {@link #TESTMAIL}, mit dem Text „Neuer Link“ (Story 3.8). */
    TESTMAIL_NEUER_LINK;

    /** Ob die Mail zur Ansicht an den Administrator geht: ohne Konto, mit Adresse im Auftrag, nie erneut gesendet. */
    public boolean testmail() {
        return this == TESTMAIL || this == TESTMAIL_NEUER_LINK;
    }
}
