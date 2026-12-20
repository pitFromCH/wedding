package ch.janaclaudio.hochzeit.gaeste.service;

/**
 * Ergebnis des Uebernehmens.
 *
 * @param importiert neu angelegte Gaeste
 * @param uebersprungen Fehlerzeilen der Vorschau plus Zeilen, deren E-Mail inzwischen vergeben ist
 */
public record ImportErgebnis(int importiert, int uebersprungen) {
}
