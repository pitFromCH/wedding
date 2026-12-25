package ch.janaclaudio.hochzeit.inhalte.service;

import ch.janaclaudio.hochzeit.common.Bereich;
import ch.janaclaudio.hochzeit.common.Berechtigung;
import ch.janaclaudio.hochzeit.gaeste.service.EigenerHaushalt;
import ch.janaclaudio.hochzeit.inhalte.service.Anlass.Programmpunkt;
import ch.janaclaudio.hochzeit.rueckmeldung.service.AnmeldeschlussStand;
import ch.janaclaudio.hochzeit.rueckmeldung.service.AnmeldeschlussVerwaltung;
import ch.janaclaudio.hochzeit.rueckmeldung.service.RueckmeldungStand;
import ch.janaclaudio.hochzeit.rueckmeldung.service.RueckmeldungVerwaltung;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;

/** Begruessung, Bereiche und Rueckmeldung der Startseite fuer das angemeldete Konto. */
@Service
public class GastSeite {

    /** Zeiten aus Prototyp V1, noch nicht bestaetigt; die Karten tragen den Hinweis "Vorlaeufiges Programm". */
    private static final Anlass APERO = new Anlass("apero", List.of(
            new Programmpunkt(LocalTime.of(14, 0), "programm.empfang"),
            new Programmpunkt(LocalTime.of(14, 30), "programm.apero-riche"),
            new Programmpunkt(LocalTime.of(15, 30), "programm.gruppenfoto"),
            new Programmpunkt(LocalTime.of(17, 0), "programm.ende")), List.of());
    private static final Anlass HOCHZEIT = new Anlass("hochzeit", List.of(
            new Programmpunkt(LocalTime.of(18, 0), "programm.trauung"),
            new Programmpunkt(LocalTime.of(19, 0), "programm.nachtessen"),
            new Programmpunkt(LocalTime.of(21, 30), "programm.torte"),
            new Programmpunkt(LocalTime.of(22, 0), "programm.tanz")), List.of());
    private static final Anlass FERIEN =
            new Anlass("ferien", List.of(), List.of("zeitraum", "unterkunft", "anreise"));

    private final Berechtigung berechtigung;
    private final EigenerHaushalt haushalt;
    private final AnmeldeschlussVerwaltung anmeldeschluss;
    private final RueckmeldungVerwaltung rueckmeldungen;

    GastSeite(Berechtigung berechtigung, EigenerHaushalt haushalt, AnmeldeschlussVerwaltung anmeldeschluss,
            RueckmeldungVerwaltung rueckmeldungen) {
        this.berechtigung = berechtigung;
        this.haushalt = haushalt;
        this.anmeldeschluss = anmeldeschluss;
        this.rueckmeldungen = rueckmeldungen;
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

    /** Gesetzter Anmeldeschluss, auch wenn vorbei; leer ohne Anlass-Rolle oder solange nicht gesetzt. */
    @PreAuthorize("isAuthenticated()")
    public Optional<AnmeldeschlussStand> anmeldeschluss() {
        return berechtigung.hatAnlass()
                ? Optional.of(anmeldeschluss.stand()).filter(AnmeldeschlussStand::gesetzt)
                : Optional.empty();
    }

    /** Eigene Rueckmeldung, auch wenn noch nichts beantwortet ist; leer ohne Anlass-Rolle. */
    @PreAuthorize("isAuthenticated()")
    public Optional<RueckmeldungStand> rueckmeldung() {
        return berechtigung.hatAnlass() ? Optional.of(rueckmeldungen.eigene()) : Optional.empty();
    }

    /** Anker der Sektion „Rueckmeldung“ auf der Startseite; ohne Anlass-Rolle {@code AccessDeniedException}. */
    @PreAuthorize("@berechtigung.hatAnlass()")
    public String rueckmeldungAnker() {
        return "rueckmeldung";
    }

    /** Eigene Bereiche in Anzeigereihenfolge; leer fuer ein Konto ohne Rolle. */
    @PreAuthorize("isAuthenticated()")
    public List<Bereich> bereiche() {
        return berechtigung.sichtbareBereiche();
    }

    /** Inhalt der Sektion, leer fuer die Wunschliste; ohne Rolle fuer den Bereich {@code AccessDeniedException}. */
    @PreAuthorize("@berechtigung.darf(#bereich)")
    public Optional<Anlass> anlass(Bereich bereich) {
        return switch (bereich) {
            case APERO -> Optional.of(APERO);
            case HOCHZEIT -> Optional.of(HOCHZEIT);
            case FERIEN -> Optional.of(FERIEN);
            case WUNSCHLISTE -> Optional.empty();
        };
    }

    /** Anker der Sektion auf der Startseite; ohne Rolle fuer den Bereich {@code AccessDeniedException}. */
    @PreAuthorize("@berechtigung.darf(#bereich)")
    public String anker(Bereich bereich) {
        return bereich.pfad();
    }
}
