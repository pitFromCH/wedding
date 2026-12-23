package ch.janaclaudio.hochzeit.zugang.web;

import ch.janaclaudio.hochzeit.common.SicherheitsKonfiguration;
import ch.janaclaudio.hochzeit.zugang.service.PasswortVergessen;
import jakarta.validation.Valid;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * „Passwort vergessen“ (Story 3.5): Formular mit der E-Mail-Adresse ({@code guest-login-card}). Jede formal
 * gueltige Adresse fuehrt per Post/Redirect/Get zur selben neutralen Antwort ({@code ?gesendet}); nur eine
 * leere oder ungueltige gibt einen Fehler am Feld. Die Adresse wird nie geloggt.
 */
@Controller
class PasswortVergessenController {

    private static final String SEITE = "passwort-vergessen";

    private final PasswortVergessen passwortVergessen;

    PasswortVergessenController(PasswortVergessen passwortVergessen) {
        this.passwortVergessen = passwortVergessen;
    }

    @GetMapping(SicherheitsKonfiguration.PASSWORT_VERGESSEN)
    String seite(@RequestParam(required = false) String gesendet, CsrfToken csrf, Model model) {
        model.addAttribute("formular", new PasswortVergessenFormular());
        return anzeigen(gesendet != null, false, csrf, model);
    }

    @PostMapping(SicherheitsKonfiguration.PASSWORT_VERGESSEN)
    String anfordern(@Valid @ModelAttribute("formular") PasswortVergessenFormular formular, BindingResult pruefung,
            CsrfToken csrf, Model model) {
        if (pruefung.hasErrors()) {
            return anzeigen(false, true, csrf, model);
        }
        passwortVergessen.anfordern(formular.getEmail());
        return "redirect:" + SicherheitsKonfiguration.PASSWORT_VERGESSEN + "?gesendet";
    }

    private static String anzeigen(boolean gesendet, boolean fehler, CsrfToken csrf, Model model) {
        // Token (und Session) vor dem Rendern erzeugen, nicht erst mitten in der Antwort.
        csrf.getToken();
        model.addAttribute("gesendet", gesendet);
        model.addAttribute("fehler", fehler);
        return SEITE;
    }
}
