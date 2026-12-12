package ch.janaclaudio.hochzeit.common;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Datenschutz und Impressum (Texte offen, vorerst Platzhalter).
 */
@Controller
public class RechtlichesController {

    @GetMapping("/datenschutz")
    String datenschutz() {
        return "rechtliches/datenschutz";
    }

    @GetMapping("/impressum")
    String impressum() {
        return "rechtliches/impressum";
    }
}
