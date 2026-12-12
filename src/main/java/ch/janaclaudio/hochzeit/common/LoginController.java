package ch.janaclaudio.hochzeit.common;

import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * Login-Karte im Gaestelayout. {@code POST /login} verarbeitet Spring Security; Fehler und
 * Abmeldung kommen als Parameter {@code fehler} bzw. {@code abgemeldet} zurueck.
 */
@Controller
public class LoginController {

    @GetMapping(SicherheitsKonfiguration.LOGIN)
    String login(@RequestParam(required = false) String fehler, @RequestParam(required = false) String abgemeldet,
            CsrfToken csrf, Model model) {
        // Token (und Session) vor dem Rendern erzeugen, nicht erst mitten in der Antwort.
        csrf.getToken();
        model.addAttribute("fehler", fehler != null);
        model.addAttribute("abgemeldet", fehler == null && abgemeldet != null);
        return "login";
    }
}
