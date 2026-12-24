package ch.janaclaudio.hochzeit.inhalte.web;

/**
 * Absolute Adressen fuer die Link-Vorschau (Open Graph) der Startseite. Titel, Beschreibung und Bildmasse stehen
 * im Gaeste-Layout.
 *
 * @param adresse Startseite
 * @param bild Vorschaubild (1200 x 630) mit Hash im Namen
 */
public record LinkVorschau(String adresse, String bild) {
}
