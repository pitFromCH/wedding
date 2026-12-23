package ch.janaclaudio.hochzeit.common;

import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * Login-Karte im Gaestelayout. {@code POST /login} verarbeitet Spring Security; Fehler (allgemein,
 * Wartezeit, Sperre), Abmeldung und abgelaufene Session kommen als Parameter {@code fehler},
 * {@code wartezeit}, {@code gesperrt}, {@code abgemeldet} bzw. {@code abgelaufen} zurueck. Es erscheint
 * immer nur eine Meldung.
 */
@Controller
public class LoginController {

    @GetMapping(SicherheitsKonfiguration.LOGIN)
    String login(@RequestParam(required = false) String fehler,
            @RequestParam(required = false) String wartezeit, @RequestParam(required = false) String gesperrt,
            @RequestParam(required = false) String abgemeldet,
            @RequestParam(required = false) String abgelaufen, CsrfToken csrf, Model model) {
        // Token (und Session) vor dem Rendern erzeugen, nicht erst mitten in der Antwort.
        csrf.getToken();
        boolean mitFehler = fehler != null || wartezeit != null || gesperrt != null;
        model.addAttribute("fehler", mitFehler);
        model.addAttribute("gesperrt", gesperrt != null);
        model.addAttribute("wartezeit", gesperrt == null && wartezeit != null);
        model.addAttribute("abgemeldet", !mitFehler && abgemeldet != null);
        model.addAttribute("abgelaufen", !mitFehler && abgemeldet == null && abgelaufen != null);
        return "login";
    }
}
