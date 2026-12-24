package ch.janaclaudio.hochzeit.dashboard.web;

import ch.janaclaudio.hochzeit.common.Sprache;
import ch.janaclaudio.hochzeit.rueckmeldung.service.AnmeldeschlussKonfliktException;
import ch.janaclaudio.hochzeit.rueckmeldung.service.AnmeldeschlussStand;
import ch.janaclaudio.hochzeit.rueckmeldung.service.AnmeldeschlussUngueltigException;
import ch.janaclaudio.hochzeit.rueckmeldung.service.AnmeldeschlussVergangenException;
import ch.janaclaudio.hochzeit.rueckmeldung.service.AnmeldeschlussVerwaltung;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Locale;
import org.springframework.context.MessageSource;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Seite „Einstellungen“ mit Karten mehrerer Bereiche, heute nur „Anmeldeschluss“. Ein vergangenes Datum fuehrt zuerst
 * auf eine Bestaetigungsseite (ohne JavaScript), die dasselbe Formular mit {@code bestaetigt=true} nochmals sendet.
 */
@Controller
@RequestMapping(EinstellungenController.PFAD)
class EinstellungenController {

    static final String PFAD = "/admin/einstellungen";
    private static final String SEITE = "admin/einstellungen";
    private static final String BESTAETIGUNG = "admin/anmeldeschluss-bestaetigung";
    private static final String FORMULAR_OBJEKT = "formular";
    private static final DateTimeFormatter KURZ = DateTimeFormatter.ofPattern("dd.MM.uuuu");

    private final AnmeldeschlussVerwaltung anmeldeschluss;
    private final MessageSource texte;

    EinstellungenController(AnmeldeschlussVerwaltung anmeldeschluss, MessageSource texte) {
        this.anmeldeschluss = anmeldeschluss;
        this.texte = texte;
    }

    @GetMapping
    String einstellungen(Model model) {
        AnmeldeschlussStand stand = anmeldeschluss.stand();
        AnmeldeschlussFormular formular = new AnmeldeschlussFormular();
        formular.setDatum(stand.gesetzt() ? stand.datum().toString() : "");
        formular.setVersion(stand.version());
        model.addAttribute(FORMULAR_OBJEKT, formular);
        return seite(model, stand);
    }

    /** Nach abgelaufener Session fuehrt der Login auf die Adresse des Formulars zurueck: weiter zur Seite. */
    @GetMapping("/anmeldeschluss")
    String zurSeite() {
        return "redirect:" + PFAD;
    }

    @PostMapping("/anmeldeschluss")
    String anmeldeschlussSetzen(@ModelAttribute(FORMULAR_OBJEKT) AnmeldeschlussFormular formular,
            BindingResult bindung, Model model, RedirectAttributes flash, Locale locale) {
        LocalDate datum = datum(formular.getDatum());
        if (datum == null) {
            bindung.rejectValue("datum", "ungueltig", text("admin.anmeldeschluss.fehler.datum", locale));
        }
        if (formular.getVersion() == null) {
            konflikt(bindung, locale);
        }
        if (bindung.hasErrors()) {
            return seite(model, anmeldeschluss.stand());
        }
        try {
            anmeldeschluss.setzen(datum, formular.getVersion(), formular.isBestaetigt());
        } catch (AnmeldeschlussVergangenException e) {
            model.addAttribute("datumText", lang(datum));
            return BESTAETIGUNG;
        } catch (AnmeldeschlussUngueltigException e) {
            bindung.rejectValue("datum", "bereich", text("admin.anmeldeschluss.fehler.bereich", locale,
                    KURZ.format(anmeldeschluss.fruehestens()), KURZ.format(anmeldeschluss.spaetestens())));
            return seite(model, anmeldeschluss.stand());
        } catch (AnmeldeschlussKonfliktException e) {
            konflikt(bindung, locale);
            return seite(model, anmeldeschluss.stand());
        }
        flash.addFlashAttribute("meldung", text("admin.anmeldeschluss.gespeichert", locale, lang(datum)));
        return "redirect:" + PFAD;
    }

    private String seite(Model model, AnmeldeschlussStand stand) {
        model.addAttribute("stand", stand);
        model.addAttribute("datumText", stand.gesetzt() ? lang(stand.datum()) : null);
        model.addAttribute("fruehestens", anmeldeschluss.fruehestens());
        model.addAttribute("spaetestens", anmeldeschluss.spaetestens());
        return SEITE;
    }

    private void konflikt(BindingResult bindung, Locale locale) {
        bindung.reject("konflikt", text("admin.anmeldeschluss.fehler.konflikt", locale));
    }

    private String text(String schluessel, Locale locale, Object... argumente) {
        return texte.getMessage(schluessel, argumente, locale);
    }

    /** @return {@code null}, wenn die Eingabe leer oder kein Datum ist */
    private static LocalDate datum(String eingabe) {
        if (eingabe == null) {
            return null;
        }
        try {
            return LocalDate.parse(eingabe.strip());
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    /** Admin-Seiten sind immer deutsch. */
    private static String lang(LocalDate datum) {
        return Sprache.DE.datumsformat().format(datum);
    }
}
