package ch.janaclaudio.hochzeit.common;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Oeffentliche Gaesteseiten ohne Fachlogik: Platzhalter-Startseite (bis Epic 3),
 * Datenschutz und Impressum (Texte offen, vorerst Platzhalter).
 */
@Controller
public class RechtlichesController {

    @GetMapping("/")
    String start() {
        return "start";
    }

    @GetMapping("/datenschutz")
    String datenschutz() {
        return "rechtliches/datenschutz";
    }

    @GetMapping("/impressum")
    String impressum() {
        return "rechtliches/impressum";
    }
}
