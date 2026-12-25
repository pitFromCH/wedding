package ch.janaclaudio.hochzeit.versand.service;

import java.util.Objects;

/**
 * Wann ein Konto einen Link bekommt. Gesperrte und geloeschte Konten bekommen nie einen, Konten mit Passwort nur
 * bei {@link Art#PASSWORT_VERGESSEN}.
 *
 * @param letzterLink nur bei {@link Art#KEIN_NEUERER_LINK}: Stand der Links beim Start des Laufs
 *        ({@link LinkErzeuger#letzterLink()}), sonst 0
 */
public record LinkRegel(Art art, long letzterLink) {

    /** Art der Bedingung. */
    public enum Art {
        /** Einzelner Link durch den Administrator: auch wenn das Konto schon Links hat. */
        EINZELN,
        /** Vom Kontoinhaber oder vom Administrator zum Zuruecksetzen ausgeloest: auch mit Passwort. */
        PASSWORT_VERGESSEN,
        /** Einladungslauf: nur, wenn das Konto noch nie einen Link bekam. */
        ERSTER_LINK,
        /** Lauf „Neue Links“: nur, wenn das Konto seit dem Start des Laufs keinen Link bekam. */
        KEIN_NEUERER_LINK
    }

    public static final LinkRegel EINZELN = new LinkRegel(Art.EINZELN, 0);
    public static final LinkRegel PASSWORT_VERGESSEN = new LinkRegel(Art.PASSWORT_VERGESSEN, 0);
    public static final LinkRegel ERSTER_LINK = new LinkRegel(Art.ERSTER_LINK, 0);

    public LinkRegel {
        Objects.requireNonNull(art, "art");
    }

    /** Kein Link, wenn das Konto schon einen neueren als {@code letzterLink} hat. */
    public static LinkRegel keinNeuererAls(long letzterLink) {
        return new LinkRegel(Art.KEIN_NEUERER_LINK, letzterLink);
    }
}
