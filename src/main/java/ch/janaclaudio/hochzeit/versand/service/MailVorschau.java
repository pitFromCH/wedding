package ch.janaclaudio.hochzeit.versand.service;

import ch.janaclaudio.hochzeit.common.Sprache;

/**
 * Texte einer Mail fuer die Vorschau im Admin, ohne Link.
 *
 * @param absender „Name &lt;Adresse&gt;“ wie im Feld From
 */
public record MailVorschau(Sprache sprache, String absender, String betreff, String anrede, String text,
        String knopf, String hinweis, String gruss) {

    @Override
    public String toString() {
        return "MailVorschau[sprache=" + sprache + "]";
    }
}
