package ch.janaclaudio.hochzeit.gaeste.service;

/**
 * Ergebnis von „Neuen Link senden“ fuer den Flash.
 *
 * @param anzeigename „Vorname Name“ des Gasts
 */
public record LinkVersand(LinkErgebnis ergebnis, String anzeigename) {

    @Override
    public String toString() {
        return "LinkVersand[ergebnis=" + ergebnis + "]";
    }
}
