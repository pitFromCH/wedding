package ch.janaclaudio.hochzeit.versand.repository;

/** Art einer Mail, persistiert als Name. Spaetere Stories ergaenzen weitere Typen. */
public enum MailTyp {
    /** Persoenlicher Link zum Passwort-Setzen; Token, Adresse und Sprache liefert zugang beim Versand. */
    MAGIC_LINK,
    /**
     * Vom Kontoinhaber angeforderter Link (Story 3.5): wie {@link #MAGIC_LINK}, aber auch fuer Konten mit
     * Passwort, mit eigenem Text und ohne Vornamen.
     */
    PASSWORT_VERGESSEN
}
