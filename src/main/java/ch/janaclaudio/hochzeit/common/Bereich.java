package ch.janaclaudio.hochzeit.common;

import java.util.Arrays;
import java.util.Optional;

/**
 * Bereiche der Startseite fuer angemeldete Gaeste in Anzeigereihenfolge. Jeder Bereich hat genau eine Rolle, die ihn
 * freischaltet; ob ein Konto ihn sehen darf, entscheidet nur {@link Berechtigung}.
 */
public enum Bereich {
    APERO(Rolle.APERO, "apero"),
    HOCHZEIT(Rolle.HOCHZEIT, "hochzeit"),
    FERIEN(Rolle.FERIEN, "ferien"),
    WUNSCHLISTE(Rolle.WUNSCHLISTE, "wunschliste");

    private final Rolle rolle;
    private final String pfad;

    Bereich(Rolle rolle, String pfad) {
        this.rolle = rolle;
        this.pfad = pfad;
    }

    /** Rolle, die den Bereich freischaltet. */
    Rolle rolle() {
        return rolle;
    }

    /** URL-Segment ({@code /gast/{pfad}}) und zugleich Anker-ID der Sektion auf der Startseite. */
    public String pfad() {
        return pfad;
    }

    /** Bereich zum URL-Segment (genaue Schreibweise), leer wenn es keinen gibt. */
    public static Optional<Bereich> vonPfad(String pfad) {
        return Arrays.stream(values()).filter(b -> b.pfad.equals(pfad)).findFirst();
    }
}
