package ch.janaclaudio.hochzeit.inhalte.service;

import ch.janaclaudio.hochzeit.common.Bereich;
import ch.janaclaudio.hochzeit.common.Berechtigung;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;

/** Bereiche der Gaeste-Seite {@code /gast} fuer das angemeldete Konto. */
@Service
public class GastSeite {

    private final Berechtigung berechtigung;

    GastSeite(Berechtigung berechtigung) {
        this.berechtigung = berechtigung;
    }

    /** Eigene Bereiche in Anzeigereihenfolge; leer fuer ein Konto ohne Rolle. */
    @PreAuthorize("isAuthenticated()")
    public List<Bereich> bereiche() {
        return berechtigung.sichtbareBereiche();
    }

    /** Anker der Sektion auf {@code /gast}; ohne Rolle fuer den Bereich {@code AccessDeniedException}. */
    @PreAuthorize("@berechtigung.darf(#bereich)")
    public String anker(Bereich bereich) {
        return bereich.pfad();
    }
}
