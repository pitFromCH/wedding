package ch.janaclaudio.hochzeit.versand.service;

import java.util.Collection;
import java.util.Map;

/** Port zu den Gaestedaten eines Laufs „Neue Links“, sonst wie {@link EinladungsEmpfaenger}. */
public interface NeueLinksEmpfaenger {

    /**
     * Aktuelle Daten der Gaeste zu den Konten; geloeschte Gaeste fehlen im Ergebnis.
     *
     * @param letzterLink Stand der Links beim Start des Laufs; wer seither einen Link bekam, hat ein Hindernis
     */
    Map<Long, LaufGast> fuer(Collection<Long> kontoIds, long letzterLink);
}
