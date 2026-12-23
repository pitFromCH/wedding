package ch.janaclaudio.hochzeit.gaeste.web;

import ch.janaclaudio.hochzeit.common.Rolle;
import ch.janaclaudio.hochzeit.gaeste.service.EmailVergebenException;
import ch.janaclaudio.hochzeit.gaeste.service.GaesteFilter;
import ch.janaclaudio.hochzeit.gaeste.service.GaesteVerwaltung;
import ch.janaclaudio.hochzeit.gaeste.service.GastAnsicht;
import ch.janaclaudio.hochzeit.gaeste.service.GastKonfliktException;
import ch.janaclaudio.hochzeit.gaeste.service.GastNichtGefundenException;
import ch.janaclaudio.hochzeit.gaeste.service.LinkVersand;
import ch.janaclaudio.hochzeit.gaeste.service.Richtung;
import ch.janaclaudio.hochzeit.gaeste.service.Sortierung;
import jakarta.validation.Valid;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import org.springframework.context.MessageSource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.validation.DefaultMessageCodesResolver;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.InitBinder;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Gaeste-Liste, Formular „Gast erfassen/bearbeiten“ und Bestaetigungsseiten fuer Sperren,
 * Reaktivieren und Loeschen als eigene Seiten (ohne JavaScript). Aktionen per POST mit CSRF und
 * Post/Redirect/Get mit Flash-Meldung ({@code meldung}, {@code hinweis} oder {@code fehler}); bei Formularfehlern
 * bleiben die Eingaben erhalten. „Neuen Link senden“ sendet ohne Bestaetigungsschritt direkt.
 * Nach dem Bearbeiten geht es zur Liste oder, mit {@code zurueck=versand}, zum Versandfortschritt.
 * Fachlogik liegt in {@link GaesteVerwaltung}.
 */
@Controller
@RequestMapping(ListenLinks.PFAD)
class GaesteController {

    static final String LISTE = "gaeste/liste";
    static final String FORMULAR = "gaeste/formular";
    static final String FORMULAR_OBJEKT = "formular";
    static final String BESTAETIGUNG = "gaeste/bestaetigung";
    private static final String ZUR_LISTE = "redirect:" + ListenLinks.PFAD;

    private final GaesteVerwaltung gaeste;
    private final MessageSource texte;

    GaesteController(GaesteVerwaltung gaeste, MessageSource texte) {
        this.gaeste = gaeste;
        this.texte = texte;
    }

    /** Fehlercodes mit Praefix {@code admin.}: Typfehler zeigen {@code admin.typeMismatch}. */
    @InitBinder(FORMULAR_OBJEKT)
    void formularBindung(WebDataBinder binder) {
        DefaultMessageCodesResolver codes = new DefaultMessageCodesResolver();
        codes.setPrefix("admin.");
        binder.setMessageCodesResolver(codes);
    }

    @GetMapping
    String liste(@RequestParam(required = false) String filter, @RequestParam(required = false) String q,
            @RequestParam(required = false) String sort, @RequestParam(required = false) String richtung,
            Model model) {
        GaesteFilter aktiverFilter = GaesteFilter.von(filter);
        String suche = q == null ? "" : q.strip();
        Sortierung sortierung = Sortierung.von(sort);
        Richtung reihenfolge = Richtung.von(richtung);
        model.addAttribute("liste", gaeste.liste(aktiverFilter, suche, sortierung, reihenfolge));
        model.addAttribute("filter", aktiverFilter);
        model.addAttribute("filterArten", GaesteFilter.values());
        model.addAttribute("suche", suche);
        model.addAttribute("sortierung", sortierung);
        model.addAttribute("spalten", Sortierung.values());
        model.addAttribute("links", new ListenLinks(aktiverFilter, suche, sortierung, reihenfolge));
        return LISTE;
    }

    @GetMapping("/neu")
    String neu(Model model) {
        model.addAttribute(FORMULAR_OBJEKT, new GastFormular());
        return formularSeite(model, null, Ruecksprung.LISTE);
    }

    @PostMapping("/neu")
    String erfassen(@Valid @ModelAttribute(FORMULAR_OBJEKT) GastFormular formular, BindingResult bindung,
            Model model, RedirectAttributes flash, Locale locale) {
        pruefeAdminBestaetigung(formular, List.of(), bindung, locale);
        if (bindung.hasErrors()) {
            return formularSeite(model, null, Ruecksprung.LISTE);
        }
        try {
            gaeste.erfassen(formular.daten());
        } catch (EmailVergebenException e) {
            emailVergeben(bindung, locale);
            return formularSeite(model, null, Ruecksprung.LISTE);
        }
        flash.addFlashAttribute("meldung", text("admin.gaeste.erfasst", locale, formular.anzeigename()));
        return ZUR_LISTE;
    }

    @GetMapping("/{id:[0-9]+}")
    String bearbeiten(@PathVariable long id, @RequestParam(required = false) String zurueck, Model model) {
        GastAnsicht gast = gaeste.finde(id).orElseThrow(GaesteController::nichtGefunden);
        model.addAttribute(FORMULAR_OBJEKT, GastFormular.aus(gast));
        return formularSeite(model, id, Ruecksprung.von(zurueck));
    }

    @PostMapping("/{id:[0-9]+}")
    String speichern(@PathVariable long id, @Valid @ModelAttribute(FORMULAR_OBJEKT) GastFormular formular,
            BindingResult bindung, @RequestParam(required = false) String zurueck, Model model,
            RedirectAttributes flash, Locale locale) {
        Ruecksprung ziel = Ruecksprung.von(zurueck);
        GastAnsicht bisher = gaeste.finde(id).orElseThrow(GaesteController::nichtGefunden);
        pruefeAdminBestaetigung(formular, bisher.rollen(), bindung, locale);
        if (formular.getHaushaltVersion() == null || formular.getKontoVersion() == null) {
            konflikt(bindung, locale);
        }
        if (bindung.hasErrors()) {
            return formularSeite(model, id, ziel);
        }
        try {
            gaeste.aendern(id, formular.getHaushaltVersion(), formular.getKontoVersion(), formular.daten());
        } catch (GastNichtGefundenException e) {
            throw nichtGefunden();
        } catch (GastKonfliktException e) {
            konflikt(bindung, locale);
            return formularSeite(model, id, ziel);
        } catch (EmailVergebenException e) {
            emailVergeben(bindung, locale);
            return formularSeite(model, id, ziel);
        }
        flash.addFlashAttribute("meldung", text("admin.gaeste.gespeichert", locale, formular.anzeigename()));
        return "redirect:" + ziel.pfad();
    }

    // ------------------------------------------- Sperren, Reaktivieren, Loeschen

    @GetMapping("/{id:[0-9]+}/sperren")
    String sperrenBestaetigen(@PathVariable long id, Model model) {
        return bestaetigung(id, Aktion.SPERREN, model);
    }

    @PostMapping("/{id:[0-9]+}/sperren")
    String sperren(@PathVariable long id, RedirectAttributes flash, Locale locale) {
        return ausfuehren(id, Aktion.SPERREN, flash, locale);
    }

    @GetMapping("/{id:[0-9]+}/reaktivieren")
    String reaktivierenBestaetigen(@PathVariable long id, Model model) {
        return bestaetigung(id, Aktion.REAKTIVIEREN, model);
    }

    @PostMapping("/{id:[0-9]+}/reaktivieren")
    String reaktivieren(@PathVariable long id, RedirectAttributes flash, Locale locale) {
        return ausfuehren(id, Aktion.REAKTIVIEREN, flash, locale);
    }

    @GetMapping("/{id:[0-9]+}/loeschen")
    String loeschenBestaetigen(@PathVariable long id, Model model) {
        return bestaetigung(id, Aktion.LOESCHEN, model);
    }

    @PostMapping("/{id:[0-9]+}/loeschen")
    String loeschen(@PathVariable long id, RedirectAttributes flash, Locale locale) {
        return ausfuehren(id, Aktion.LOESCHEN, flash, locale);
    }

    // ------------------------------------------------------ Neuen Link senden

    /**
     * Sendet sofort einen neuen persoenlichen Link (kein Bestaetigungsschritt); der Flash zeigt den
     * echten Ausgang. Gesperrte Gaeste und Gaeste mit Passwort bekommen nichts (Fehler-Alert).
     */
    @PostMapping("/{id:[0-9]+}/link")
    String neuenLinkSenden(@PathVariable long id, RedirectAttributes flash, Locale locale) {
        LinkVersand ergebnis;
        try {
            ergebnis = gaeste.neuenLinkSenden(id);
        } catch (GastNichtGefundenException e) {
            throw nichtGefunden();
        }
        String schluessel = "admin.gaeste.link." + ergebnis.ergebnis().name();
        flash.addFlashAttribute(switch (ergebnis.ergebnis()) {
            case GESENDET -> "meldung";
            case NOCH_UNTERWEGS -> "hinweis";
            case FEHLGESCHLAGEN, GESPERRT, PASSWORT_GESETZT -> "fehler";
        }, text(schluessel, locale, ergebnis.anzeigename()));
        return ZUR_LISTE;
    }

    /** Bestaetigungsseite: Frage, Folgen, „Abbrechen“ mit Fokus und Aktionsknopf (POST auf dieselbe URL). */
    private String bestaetigung(long id, Aktion aktion, Model model) {
        GastAnsicht gast = gaeste.finde(id).orElseThrow(GaesteController::nichtGefunden);
        model.addAttribute("gast", gast);
        model.addAttribute("aktion", aktion);
        return BESTAETIGUNG;
    }

    private String ausfuehren(long id, Aktion aktion, RedirectAttributes flash, Locale locale) {
        GastAnsicht gast = gaeste.finde(id).orElseThrow(GaesteController::nichtGefunden);
        try {
            switch (aktion) {
                case SPERREN -> gaeste.sperren(id);
                case REAKTIVIEREN -> gaeste.reaktivieren(id);
                case LOESCHEN -> gaeste.loeschen(id);
            }
        } catch (GastNichtGefundenException e) {
            throw nichtGefunden();
        }
        flash.addFlashAttribute("meldung",
                text("admin.gaeste." + aktion.schluessel() + ".erledigt", locale, gast.vorname() + " " + gast.name()));
        return ZUR_LISTE;
    }

    /** ADMINISTRATOR neu vergeben nur mit angehakter Bestaetigung; bestehende Vergabe bleibt ohne. */
    private void pruefeAdminBestaetigung(GastFormular formular, Collection<Rolle> bisherigeRollen,
            BindingResult bindung, Locale locale) {
        boolean neuAdmin = formular.getRollen().contains(Rolle.ADMINISTRATOR)
                && !bisherigeRollen.contains(Rolle.ADMINISTRATOR);
        if (neuAdmin && !formular.isAdminBestaetigt()) {
            bindung.rejectValue("adminBestaetigt", "bestaetigung", text("admin.gaeste.fehler.admin", locale));
        }
    }

    private void emailVergeben(BindingResult bindung, Locale locale) {
        bindung.rejectValue("email", "vergeben", text("admin.gaeste.fehler.email.vergeben", locale));
    }

    private void konflikt(BindingResult bindung, Locale locale) {
        bindung.reject("konflikt", text("admin.gaeste.fehler.konflikt", locale));
    }

    private static String formularSeite(Model model, Long id, Ruecksprung zurueck) {
        model.addAttribute("zurueck", zurueck);
        model.addAttribute("id", id);
        model.addAttribute("rollenAuswahl", GaesteVerwaltung.ROLLEN_REIHENFOLGE);
        return FORMULAR;
    }

    private String text(String schluessel, Locale locale, Object... argumente) {
        return texte.getMessage(schluessel, argumente, locale);
    }

    private static ResponseStatusException nichtGefunden() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND);
    }
}
