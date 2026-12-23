package ch.janaclaudio.hochzeit.versand.service;

import java.util.Collection;
import java.util.Map;

/**
 * Port zu den Gaestedaten eines Einladungslaufs: versand kennt nur die {@code kontoId}, Namen und Adressen
 * liefert die Implementierung in gaeste (Abhaengigkeit nur {@code gaeste -> versand}). Nur fuer den
 * Administrator; der Versand selbst braucht den Port nicht. Andere Arten von Laeufen haben andere Regeln und
 * bekommen einen eigenen Port ({@link NeueLinksEmpfaenger}).
 */
public interface EinladungsEmpfaenger {

    /** Aktuelle Daten der Gaeste zu den Konten; geloeschte Gaeste fehlen im Ergebnis. */
    Map<Long, LaufGast> fuer(Collection<Long> kontoIds);

    /** Wie viele Gaeste jetzt eine Einladung bekaemen, wie in der Vorschau von „Einladungen senden“. */
    int offene();
}
