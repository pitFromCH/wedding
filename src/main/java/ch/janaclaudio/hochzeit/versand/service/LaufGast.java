package ch.janaclaudio.hochzeit.versand.service;

import java.util.Objects;

/**
 * Aktuelle Daten eines Empfaengers fuer Fehlerliste und erneutes Senden; versand selbst kennt nur die
 * {@code kontoId}.
 *
 * @param hindernis warum der Gast die Mail des Laufs nicht (mehr) bekommt, {@code null}, wenn er sie braucht
 */
public record LaufGast(long haushaltId, String vorname, String name, String email, Fehlergrund hindernis) {

    public LaufGast {
        Objects.requireNonNull(vorname, "vorname");
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(email, "email");
    }

    public String anzeigename() {
        return vorname + " " + name;
    }

    @Override
    public String toString() {
        return "LaufGast[haushaltId=" + haushaltId + ", hindernis=" + hindernis + "]";
    }
}
