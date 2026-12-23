package ch.janaclaudio.hochzeit.zugang.service;

import java.time.Instant;
import java.util.Objects;

/**
 * Einladungsstand eines Kontos, berechnet aus Passwort und neuestem Magic Link.
 *
 * @param gueltigBis Ablauf des neuesten Links, {@code null} ohne Link oder mit Passwort
 * @param erstelltAm wann der neueste Link entstand, {@code null} ohne Link oder mit Passwort
 * @param linkId Nummer des neuesten Links, steigt mit jedem Link; 0 ohne Link oder mit Passwort
 */
public record LinkStand(Zustand zustand, Instant gueltigBis, Instant erstelltAm, long linkId) {

    public LinkStand {
        Objects.requireNonNull(zustand, "zustand");
    }

    /** Zustand fuer die Anzeige. */
    public enum Zustand {
        /** Noch nie ein Link versendet. */
        KEIN_LINK,
        /** Neuester Link ist noch verwendbar. */
        OFFEN,
        /** Neuester Link ist abgelaufen, verwendet oder ersetzt, aber kein Passwort gesetzt. */
        ABGELAUFEN,
        /** Das Konto hat ein Passwort. */
        PASSWORT_GESETZT
    }

    public static final LinkStand KEIN_LINK = new LinkStand(Zustand.KEIN_LINK, null, null, 0);
    public static final LinkStand PASSWORT_GESETZT = new LinkStand(Zustand.PASSWORT_GESETZT, null, null, 0);
}
