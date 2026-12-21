package ch.janaclaudio.hochzeit.zugang.service;

import java.time.Instant;
import java.util.Objects;

/**
 * Einladungsstand eines Kontos, berechnet aus Passwort und neuestem Magic Link.
 *
 * @param gueltigBis Ablauf des neuesten Links, {@code null} ohne Link oder mit Passwort
 */
public record LinkStand(Zustand zustand, Instant gueltigBis) {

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

    public static final LinkStand KEIN_LINK = new LinkStand(Zustand.KEIN_LINK, null);
}
