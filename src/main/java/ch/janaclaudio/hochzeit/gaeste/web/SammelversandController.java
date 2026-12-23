package ch.janaclaudio.hochzeit.gaeste.web;

import ch.janaclaudio.hochzeit.common.Sprache;
import ch.janaclaudio.hochzeit.gaeste.service.EmpfaengerGeaendertException;
import ch.janaclaudio.hochzeit.gaeste.service.NachsendenVeraltetException;
import ch.janaclaudio.hochzeit.gaeste.service.SammelAuswahl;
import ch.janaclaudio.hochzeit.gaeste.service.SammelVorschau;
import ch.janaclaudio.hochzeit.gaeste.service.Sammelversand;
import ch.janaclaudio.hochzeit.versand.service.Ausgang;
import ch.janaclaudio.hochzeit.versand.service.LaufAktivException;
import java.util.Locale;
import java.util.Optional;
import org.springframework.context.MessageSource;
import org.springframework.security.core.Authentication;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Gemeinsamer Ablauf gesammelter Mails; je Art eine Unterklasse mit eigener Adresse. Vorschau, „Testmail an mich“
 * und Bestaetigung als eigene Seite (ohne JavaScript). Vorschau und Bestaetigung reichen den Stand der Empfaenger
 * weiter; weicht er ab, startet nichts und die neue Vorschau zeigt einen Fehler-Alert. Nach dem Start geht es zum
 * Fortschritt (versand). Gilt „Nachsenden“ nicht mehr, folgt mit einem Hinweis die normale Vorschau.
 */
abstract class SammelversandController {

    static final String VORSCHAU = "gaeste/einladungen";
    static final String BESTAETIGUNG = "gaeste/einladungen-bestaetigung";
    private static final String ZUM_FORTSCHRITT = "redirect:/admin/versand";

    private final Sammelversand sammelversand;
    private final MessageSource texte;
    /** An alle Empfaenger dieser Art. */
    private final SammelAuswahl alle;

    SammelversandController(Sammelversand sammelversand, MessageSource texte, SammelAuswahl alle) {
        this.sammelversand = sammelversand;
        this.texte = texte;
        this.alle = alle;
    }

    /**
     * Auswahl aus der Adresse; ohne „Nachsenden“ immer an alle.
     *
     * @param lauf Wert von {@code ?lauf=}, {@code null} ohne
     */
    SammelAuswahl auswahl(String lauf) {
        return alle;
    }

    @GetMapping
    String vorschau(@RequestParam(required = false) String sprache, @RequestParam(required = false) String lauf,
            Model model, Locale locale) {
        try {
            return vorschau(auswahl(lauf), sprache, model);
        } catch (NachsendenVeraltetException e) {
            // Ohne Umleitung, sonst ginge ein Flash von vorher verloren.
            model.addAttribute("hinweis", text("admin.neue-links.veraltet", locale));
            return vorschau(alle, sprache, model);
        }
    }

    private String vorschau(SammelAuswahl auswahl, String sprache, Model model) {
        model.addAttribute("vorschau", sammelversand.vorschau(auswahl, sprache(sprache)));
        model.addAttribute("links", new SammelLinks(auswahl));
        return VORSCHAU;
    }

    @PostMapping("/testmail")
    String testmail(@RequestParam(required = false) String sprache, @RequestParam(required = false) String lauf,
            Authentication anmeldung, RedirectAttributes flash, Locale locale) {
        SammelAuswahl auswahl = auswahl(lauf);
        String adresse = anmeldung.getName();
        Optional<Ausgang> ausgang;
        try {
            ausgang = sammelversand.testmail(auswahl, sprache(sprache), adresse);
        } catch (NachsendenVeraltetException e) {
            return veraltet(flash, locale);
        }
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
        SammelLinks links = new SammelLinks(auswahl);
        return "redirect:" + sprache(sprache).map(links::vorschau).orElseGet(links::vorschau);
    }

    @GetMapping("/senden")
    String bestaetigen(@RequestParam(required = false) String stand, @RequestParam(required = false) String lauf,
            Model model, RedirectAttributes flash, Locale locale) {
        SammelAuswahl auswahl = auswahl(lauf);
        if (stand == null) {
            // Direkter Aufruf oder Rueckkehr nach dem Login: zuerst die Vorschau.
            return zurVorschau(auswahl);
        }
        SammelVorschau vorschau;
        try {
            vorschau = sammelversand.vorschau(auswahl, Optional.empty());
        } catch (NachsendenVeraltetException e) {
            return veraltet(flash, locale);
        }
        if (vorschau.laufAktiv()) {
            return laufAktiv(flash, locale);
        }
        if (!vorschau.startbar() || !vorschau.stand().equals(stand)) {
            return geaendert(auswahl, flash, locale);
        }
        model.addAttribute("vorschau", vorschau);
        model.addAttribute("links", new SammelLinks(auswahl));
        return BESTAETIGUNG;
    }

    @PostMapping("/senden")
    String senden(@RequestParam(required = false) String stand, @RequestParam(required = false) String lauf,
            RedirectAttributes flash, Locale locale) {
        SammelAuswahl auswahl = auswahl(lauf);
        try {
            sammelversand.starten(auswahl, stand);
        } catch (LaufAktivException e) {
            return laufAktiv(flash, locale);
        } catch (NachsendenVeraltetException e) {
            return veraltet(flash, locale);
        } catch (EmpfaengerGeaendertException e) {
            return geaendert(auswahl, flash, locale);
        }
        return ZUM_FORTSCHRITT;
    }

    /** Ein laufender Versand ist immer der neueste: „Nachsenden“ gilt danach nicht mehr. */
    private String laufAktiv(RedirectAttributes flash, Locale locale) {
        flash.addFlashAttribute("fehler", text("admin.einladungen.fehler.lauf", locale));
        return zurVorschau(alle);
    }

    private String geaendert(SammelAuswahl auswahl, RedirectAttributes flash, Locale locale) {
        flash.addFlashAttribute("fehler", text("admin.einladungen.fehler.geaendert", locale));
        return zurVorschau(auswahl);
    }

    private String veraltet(RedirectAttributes flash, Locale locale) {
        flash.addFlashAttribute("hinweis", text("admin.neue-links.veraltet", locale));
        return zurVorschau(alle);
    }

    private static String zurVorschau(SammelAuswahl auswahl) {
        return "redirect:" + new SammelLinks(auswahl).vorschau();
    }

    /** Sprachcode aus der Adresse; unbekannte Werte wie keine Auswahl. */
    private static Optional<Sprache> sprache(String code) {
        return Sprache.von(code == null ? null : Locale.of(code));
    }

    private String text(String schluessel, Locale locale, Object... argumente) {
        return texte.getMessage(schluessel, argumente, locale);
    }
}
