package ch.janaclaudio.hochzeit.inhalte.web;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Gaeste-Seite {@code /gast} (nur angemeldet, Regel in der Sicherheitskonfiguration). Vorlaeufig
 * (Story 3.2) mit Begruessung und Abmelden; Story 3.3 ergaenzt die Bereiche nach Rolle.
 */
@Controller
class GastController {

    @GetMapping("/gast")
    String start() {
        return "gast/start";
    }
}
