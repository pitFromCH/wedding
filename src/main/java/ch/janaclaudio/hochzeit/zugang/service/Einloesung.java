package ch.janaclaudio.hochzeit.zugang.service;

import ch.janaclaudio.hochzeit.common.Sprache;
import java.util.Objects;
import java.util.Set;
import org.springframework.security.core.userdetails.UserDetails;

/**
 * Ergebnis von Pruefen oder Einloesen eines Magic Links.
 *
 * @param stand    Zustand des Links bzw. Ausgang der Einloesung
 * @param sprache  Profilsprache des Kontos, {@code null} bei ungueltigem Link
 * @param fehler   Passwortfehler, nur bei {@link Stand#PASSWORT_UNGUELTIG} nicht leer
 * @param benutzer Principal fuer die Anmeldung (ohne Passwort-Hash), nur bei {@link Stand#EINGELOEST}
 */
public record Einloesung(Stand stand, Sprache sprache, Set<PasswortFehler> fehler, UserDetails benutzer) {

    public Einloesung {
        Objects.requireNonNull(stand, "stand");
        fehler = Set.copyOf(fehler);
    }

    static final Einloesung UNGUELTIG = new Einloesung(Stand.UNGUELTIG, null, Set.of(), null);

    /** Zustand des Links bzw. Ausgang der Einloesung. */
    public enum Stand {
        /** Link verwendbar, Konto nicht gesperrt: Formular zeigen. */
        GUELTIG,
        /** Unbekannt, eingeloest, abgelaufen oder ersetzt. */
        UNGUELTIG,
        /** Link verwendbar, aber das Konto ist gesperrt. */
        GESPERRT,
        /** Link verwendbar, Passwort verletzt die Regeln; nichts gespeichert. */
        PASSWORT_UNGUELTIG,
        /** Passwort gesetzt, Link eingeloest. */
        EINGELOEST
    }
}
