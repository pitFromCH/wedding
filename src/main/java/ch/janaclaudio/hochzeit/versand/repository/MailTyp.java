package ch.janaclaudio.hochzeit.versand.repository;

/** Art einer Mail, persistiert als Name. Spaetere Stories ergaenzen weitere Typen. */
public enum MailTyp {
    /** Persoenlicher Link zum Passwort-Setzen; Token, Adresse und Sprache liefert zugang beim Versand. */
    MAGIC_LINK
}
