package ch.janaclaudio.hochzeit.common;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Objects;

/**
 * Zielzeitpunkt des Countdowns ({@code hochzeit.ziel}, Ortszeit {@link #ZONE}) und die Phase
 * relativ zur aktuellen Uhr: vor dem Ziel, am Zieltag (ab Ziel bis Mitternacht Zuerich) und danach.
 */
public class HochzeitsZiel {

    /** Zeitzone fuer Ziel und Tagesgrenzen. */
    public static final ZoneId ZONE = ZoneId.of("Europe/Zurich");

    /** Phase relativ zum Ziel. */
    public enum Phase {
        VORHER,
        HEUTE,
        DANACH
    }

    private final ZonedDateTime zeitpunkt;
    private final ZonedDateTime tagesende;
    private final Clock uhr;

    public HochzeitsZiel(LocalDateTime ziel, Clock uhr) {
        Objects.requireNonNull(ziel, "hochzeit.ziel");
        this.uhr = Objects.requireNonNull(uhr, "uhr");
        this.zeitpunkt = ziel.atZone(ZONE);
        this.tagesende = ziel.toLocalDate().plusDays(1).atStartOfDay(ZONE);
    }

    /** Ziel mit Zuercher Offset, z. B. {@code 2027-08-07T00:00+02:00}. */
    public ZonedDateTime zeitpunkt() {
        return zeitpunkt;
    }

    /** Mitternacht nach dem Zieltag (Zuercher Ortszeit), Ende der Phase {@link Phase#HEUTE}. */
    public ZonedDateTime tagesende() {
        return tagesende;
    }

    public LocalDate tag() {
        return zeitpunkt.toLocalDate();
    }

    /** ISO-Zeitpunkt mit Offset fuer {@code data-*} (Sekunden nur, wenn nicht null). */
    public String zeitpunktIso() {
        return zeitpunkt.toOffsetDateTime().toString();
    }

    public String tagesendeIso() {
        return tagesende.toOffsetDateTime().toString();
    }

    public Phase phase() {
        Instant jetzt = uhr.instant();
        if (jetzt.isBefore(zeitpunkt.toInstant())) {
            return Phase.VORHER;
        }
        return jetzt.isBefore(tagesende.toInstant()) ? Phase.HEUTE : Phase.DANACH;
    }
}
