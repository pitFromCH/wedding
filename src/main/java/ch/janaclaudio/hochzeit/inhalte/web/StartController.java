package ch.janaclaudio.hochzeit.inhalte.web;

import ch.janaclaudio.hochzeit.common.AppAdresse;
import ch.janaclaudio.hochzeit.common.Bereich;
import ch.janaclaudio.hochzeit.common.HochzeitsZiel;
import ch.janaclaudio.hochzeit.common.Sprache;
import ch.janaclaudio.hochzeit.inhalte.service.Anlass;
import ch.janaclaudio.hochzeit.inhalte.service.GastSeite;
import java.security.Principal;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.resource.ResourceUrlProvider;

/**
 * Gemeinsame Startseite {@code /}: fuer alle Foto, Namen, Datum und Countdown; mit Login dazu persoenliche
 * Begruessung, Navigation, Brautpaar, Sektionen der eigenen Bereiche und Rueckmeldung. {@code /gast} und
 * {@code /gast/{bereich}} (nur angemeldet, Regel in der
 * Sicherheitskonfiguration) fuehren als alte Adressen hierher bzw. zur Sektion; ohne Rolle 403, unbekannter
 * Bereich 404.
 */
@Controller
class StartController {

    private static final String VORSCHAUBILD = "/img/jana-claudio-vorschau.jpg";

    private final HochzeitsZiel ziel;
    private final GastSeite seite;
    private final ResourceUrlProvider assets;
    private final String adresse;

    StartController(HochzeitsZiel ziel, GastSeite seite, ResourceUrlProvider assets,
            @Value("${app.basis-url:}") String basisUrl,
            @Value("${server.servlet.context-path:/}") String kontextpfad) {
        this.ziel = ziel;
        this.seite = seite;
        this.assets = assets;
        this.adresse = AppAdresse.startseite(basisUrl, kontextpfad);
    }

    /** @param konto angemeldetes Konto, {@code null} ohne Login */
    @GetMapping("/")
    String start(Principal konto, Locale locale, Model model) {
        Sprache sprache = Sprache.von(locale).orElse(Sprache.STANDARD);
        model.addAttribute("phase", ziel.phase().name());
        model.addAttribute("zielIso", ziel.zeitpunktIso());
        model.addAttribute("tagesendeIso", ziel.tagesendeIso());
        model.addAttribute("datumIso", ziel.tag().toString());
        model.addAttribute("datum", sprache.datumsformat().format(ziel.tag()));
        model.addAttribute("linkVorschau", new LinkVorschau(adresse, vorschaubild()));
        // Ohne Login bleiben diese Werte null: keine Navigation, keine Sektionen, dafuer "Anmelden".
        if (konto != null) {
            List<Bereich> bereiche = seite.bereiche();
            model.addAttribute("bereiche", bereiche);
            model.addAttribute("anlaesse", anlaesse(bereiche));
            model.addAttribute("brautpaar", seite.zeigtBrautpaar());
            model.addAttribute("vorname", seite.vorname().orElse(null));
            seite.anmeldeschluss().ifPresent(stand -> {
                model.addAttribute("anmeldeschlussIso", stand.datum().toString());
                model.addAttribute("anmeldeschluss", sprache.datumsformat().format(stand.datum()));
                model.addAttribute("anmeldeschlussVorbei", stand.vorbei());
            });
            seite.rueckmeldung().ifPresent(stand -> {
                model.addAttribute("rueckmeldungStand", stand);
                // Nach einem Fehler kommt das Formular mit den Eingaben per Flash (RueckmeldungController).
                if (!model.containsAttribute(RueckmeldungFormular.NAME)) {
                    model.addAttribute(RueckmeldungFormular.NAME, RueckmeldungFormular.aus(stand));
                }
            });
        }
        return "start";
    }

    @GetMapping("/gast")
    String alteAdresse() {
        return "redirect:/";
    }

    @GetMapping("/gast/{bereich}")
    String bereich(@PathVariable("bereich") String pfad) {
        Bereich bereich = Bereich.vonPfad(pfad)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        return "redirect:/#" + seite.anker(bereich);
    }

    /** Inhalte der Bereiche, die eine Info-Karte haben. */
    private Map<Bereich, Anlass> anlaesse(List<Bereich> bereiche) {
        Map<Bereich, Anlass> anlaesse = new EnumMap<>(Bereich.class);
        bereiche.forEach(b -> seite.anlass(b).ifPresent(a -> anlaesse.put(b, a)));
        return anlaesse;
    }

    private String vorschaubild() {
        String mitHash = assets.getForLookupPath(VORSCHAUBILD);
        return adresse + (mitHash == null ? VORSCHAUBILD : mitHash).substring(1);
    }
}
