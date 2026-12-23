package ch.janaclaudio.hochzeit.gaeste.web;

import ch.janaclaudio.hochzeit.common.Sprache;
import ch.janaclaudio.hochzeit.gaeste.service.Einladungen;
import ch.janaclaudio.hochzeit.gaeste.service.EinladungsVorschau;
import ch.janaclaudio.hochzeit.gaeste.service.EmpfaengerGeaendertException;
import ch.janaclaudio.hochzeit.versand.service.Ausgang;
import ch.janaclaudio.hochzeit.versand.service.LaufAktivException;
import java.util.Locale;
import java.util.Optional;
import org.springframework.context.MessageSource;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * „Einladungen senden“: Vorschau, „Testmail an mich“ und Bestaetigung als eigene Seite (ohne JavaScript).
 * Vorschau und Bestaetigung reichen den Stand der Empfaenger weiter; weicht er ab, startet nichts und die
 * neue Vorschau zeigt einen Fehler-Alert. Nach dem Start geht es zum Fortschritt (versand).
 */
@Controller
@RequestMapping(EinladungenController.PFAD)
class EinladungenController {

    static final String PFAD = ListenLinks.PFAD + "/einladungen";
    static final String VORSCHAU = "gaeste/einladungen";
    static final String BESTAETIGUNG = "gaeste/einladungen-bestaetigung";
    private static final String ZUR_VORSCHAU = "redirect:" + PFAD;
    private static final String ZUM_FORTSCHRITT = "redirect:/admin/versand";

    private final Einladungen einladungen;
    private final MessageSource texte;

    EinladungenController(Einladungen einladungen, MessageSource texte) {
        this.einladungen = einladungen;
        this.texte = texte;
    }

    @GetMapping
    String vorschau(@RequestParam(required = false) String sprache, Model model) {
        model.addAttribute("vorschau", einladungen.vorschau(sprache(sprache)));
        return VORSCHAU;
    }

    @PostMapping("/testmail")
    String testmail(@RequestParam(required = false) String sprache, Authentication anmeldung,
            RedirectAttributes flash, Locale locale) {
        String adresse = anmeldung.getName();
        Optional<Ausgang> ausgang = einladungen.testmail(sprache(sprache), adresse);
        if (ausgang.isEmpty()) {
            flash.addFlashAttribute("fehler", text("admin.einladungen.fehler.geaendert", locale));
        } else {
            switch (ausgang.get()) {
                case GESENDET -> flash.addFlashAttribute("meldung",
                        text("admin.einladungen.testmail.gesendet", locale, adresse));
                case OFFEN -> flash.addFlashAttribute("hinweis",
                        text("admin.einladungen.testmail.unterwegs", locale, adresse));
                case FEHLGESCHLAGEN -> flash.addFlashAttribute("fehler",
                        text("admin.einladungen.testmail.fehlgeschlagen", locale, adresse));
            }
        }
        sprache(sprache).ifPresent(s -> flash.addAttribute("sprache", s.code()));
        return ZUR_VORSCHAU;
    }

    @GetMapping("/senden")
    String bestaetigen(@RequestParam(required = false) String stand, Model model, RedirectAttributes flash,
            Locale locale) {
        if (stand == null) {
            // Direkter Aufruf oder Rueckkehr nach dem Login: zuerst die Vorschau.
            return ZUR_VORSCHAU;
        }
        EinladungsVorschau vorschau = einladungen.vorschau(Optional.empty());
        if (vorschau.laufAktiv()) {
            return laufAktiv(flash, locale);
        }
        if (!vorschau.startbar() || !vorschau.stand().equals(stand)) {
            return geaendert(flash, locale);
        }
        model.addAttribute("vorschau", vorschau);
        return BESTAETIGUNG;
    }

    @PostMapping("/senden")
    String senden(@RequestParam(required = false) String stand, RedirectAttributes flash, Locale locale) {
        try {
            einladungen.starten(stand);
        } catch (LaufAktivException e) {
            return laufAktiv(flash, locale);
        } catch (EmpfaengerGeaendertException e) {
            return geaendert(flash, locale);
        }
        return ZUM_FORTSCHRITT;
    }

    private String laufAktiv(RedirectAttributes flash, Locale locale) {
        flash.addFlashAttribute("fehler", text("admin.einladungen.fehler.lauf", locale));
        return ZUR_VORSCHAU;
    }

    private String geaendert(RedirectAttributes flash, Locale locale) {
        flash.addFlashAttribute("fehler", text("admin.einladungen.fehler.geaendert", locale));
        return ZUR_VORSCHAU;
    }

    /** Sprachcode aus der Adresse; unbekannte Werte wie keine Auswahl. */
    private static Optional<Sprache> sprache(String code) {
        return Sprache.von(code == null ? null : Locale.of(code));
    }

    private String text(String schluessel, Locale locale, Object... argumente) {
        return texte.getMessage(schluessel, argumente, locale);
    }
}
