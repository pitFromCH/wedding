package ch.janaclaudio.hochzeit.versand.service;

import java.util.Collection;
import java.util.Map;
import java.util.Objects;

/**
 * Port zu den Gaestedaten eines Einladungslaufs: versand kennt nur die {@code kontoId}, Namen und Adressen
 * liefert die Implementierung in gaeste (Abhaengigkeit nur {@code gaeste -> versand}). Nur fuer den
 * Administrator; der Versand selbst braucht den Port nicht. Andere Arten von Laeufen haben andere Regeln und
 * bekommen einen eigenen Port.
 */
public interface EinladungsEmpfaenger {

    /** Aktuelle Daten der Gaeste zu den Konten; geloeschte Gaeste fehlen im Ergebnis. */
    Map<Long, Gast> fuer(Collection<Long> kontoIds);

    /** Wie viele Gaeste jetzt eine Einladung bekaemen, wie in der Vorschau von „Einladungen senden“. */
    int offene();

    /**
     * @param hindernis warum der Gast keine Einladung (mehr) bekommt, {@code null}, wenn er einladbar ist
     */
    record Gast(long haushaltId, String vorname, String name, String email, Fehlergrund hindernis) {

        public Gast {
            Objects.requireNonNull(vorname, "vorname");
            Objects.requireNonNull(name, "name");
            Objects.requireNonNull(email, "email");
        }

        public String anzeigename() {
            return vorname + " " + name;
        }

        @Override
        public String toString() {
            return "Gast[haushaltId=" + haushaltId + ", hindernis=" + hindernis + "]";
        }
    }
}
