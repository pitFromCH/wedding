package ch.janaclaudio.hochzeit.versand.service;

/**
 * Port fuer Magic-Link-Mails: versand kennt nur die {@code kontoId}, die Implementierung liegt in
 * zugang (Abhaengigkeit nur {@code zugang -> versand}). Wird beim Versand in der laufenden
 * Transaktion aufgerufen; scheitert danach SMTP, rollt die Transaktion zurueck und es gibt kein
 * neues Token (aeltere Links bleiben gueltig).
 */
public interface LinkErzeuger {

    /**
     * Erzeugt ein neues Token fuer das Konto und macht alle aelteren Links des Kontos ungueltig.
     *
     * @return Token (Klartext, nur fuer die Mail), Ablaufzeit sowie aktuelle Adresse und Sprache
     * @throws LinkNichtMoeglichException wenn das Konto gesperrt oder geloescht ist oder schon ein
     *         Passwort hat
     */
    NeuerLink erzeuge(long kontoId);
}
