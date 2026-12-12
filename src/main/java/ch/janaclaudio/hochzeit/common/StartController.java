package ch.janaclaudio.hochzeit.common;

import java.util.Locale;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Platzhalter-Startseite im Look des Live-Platzhalters (bis Epic 3): Namen, Datum in der
 * aktiven Sprache und Countdown; Ziel von "Zur Homepage".
 */
@Controller
public class StartController {

    private final HochzeitsZiel ziel;

    StartController(HochzeitsZiel ziel) {
        this.ziel = ziel;
    }

    @GetMapping("/")
    String start(Locale locale, Model model) {
        Sprache sprache = Sprache.von(locale).orElse(Sprache.STANDARD);
        model.addAttribute("phase", ziel.phase().name());
        model.addAttribute("zielIso", ziel.zeitpunktIso());
        model.addAttribute("tagesendeIso", ziel.tagesendeIso());
        model.addAttribute("datumIso", ziel.tag().toString());
        model.addAttribute("datum", sprache.datumsformat().format(ziel.tag()));
        return "start";
    }
}
