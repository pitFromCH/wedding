package ch.janaclaudio.hochzeit.versand.service;

/**
 * Port fuer Magic-Link-Mails: versand kennt nur die {@code kontoId}, die Implementierung liegt in
 * zugang (Abhaengigkeit nur {@code zugang -> versand}). Wird beim Versand in der laufenden
 * Transaktion aufgerufen; scheitert danach SMTP, rollt die Transaktion zurueck und es gibt kein
 * neues Token (aeltere Links bleiben gueltig).
 */
public interface LinkErzeuger {

    /**
     * Erzeugt ein neues Token fuer das Konto und macht alle aelteren Links des Kontos ungueltig. Die Regel wird in
     * derselben Transaktion geprueft; lehnt sie ab, bleiben die bisherigen Links unveraendert.
     *
     * @return Token (Klartext, nur fuer die Mail), Ablaufzeit sowie aktuelle Adresse und Sprache
     * @throws LinkNichtMoeglichException wenn das Konto nach der Regel keinen Link bekommt
     */
    NeuerLink erzeuge(long kontoId, LinkRegel regel);

    /**
     * Stand der Links aller Konten: ein spaeter erzeugter Link hat immer eine hoehere Nummer. Fuer
     * {@link LinkRegel#keinNeuererAls(long)}; genauer als ein Zeitpunkt, den MariaDB auf Sekunden kuerzt.
     *
     * @return Nummer des neuesten Links, 0 ohne Links
     */
    long letzterLink();
}
