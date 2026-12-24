package ch.janaclaudio.hochzeit.inhalte.service;

import ch.janaclaudio.hochzeit.common.Bereich;
import ch.janaclaudio.hochzeit.common.Berechtigung;
import ch.janaclaudio.hochzeit.gaeste.service.EigenerHaushalt;
import java.util.List;
import java.util.Optional;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;

/** Begruessung und Bereiche der Startseite fuer das angemeldete Konto. */
@Service
public class GastSeite {

    private final Berechtigung berechtigung;
    private final EigenerHaushalt haushalt;

    GastSeite(Berechtigung berechtigung, EigenerHaushalt haushalt) {
        this.berechtigung = berechtigung;
        this.haushalt = haushalt;
    }

    /** Vorname fuer die Begruessung; leer ohne Haushalt (Admin). */
    @PreAuthorize("isAuthenticated()")
    public Optional<String> vorname() {
        return haushalt.vorname();
    }

    /** Kurzvorstellung des Brautpaars: ab einer beliebigen Rolle (FR-51), auch nur WUNSCHLISTE. */
    @PreAuthorize("isAuthenticated()")
    public boolean zeigtBrautpaar() {
        return !berechtigung.sichtbareBereiche().isEmpty();
    }

    /** Eigene Bereiche in Anzeigereihenfolge; leer fuer ein Konto ohne Rolle. */
    @PreAuthorize("isAuthenticated()")
    public List<Bereich> bereiche() {
        return berechtigung.sichtbareBereiche();
    }

    /** Anker der Sektion auf der Startseite; ohne Rolle fuer den Bereich {@code AccessDeniedException}. */
    @PreAuthorize("@berechtigung.darf(#bereich)")
    public String anker(Bereich bereich) {
        return bereich.pfad();
    }
}
