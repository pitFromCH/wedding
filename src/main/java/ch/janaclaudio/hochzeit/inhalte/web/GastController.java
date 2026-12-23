package ch.janaclaudio.hochzeit.inhalte.web;

import ch.janaclaudio.hochzeit.common.Bereich;
import ch.janaclaudio.hochzeit.inhalte.service.GastSeite;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.server.ResponseStatusException;

/**
 * Gaeste-Seite {@code /gast} (nur angemeldet, Regel in der Sicherheitskonfiguration): One-Pager mit
 * Navigation und Sektionen nur fuer die eigenen Bereiche. {@code /gast/{bereich}} springt zur
 * Sektion, antwortet ohne Rolle mit 403 und bei unbekanntem Bereich mit 404.
 */
@Controller
class GastController {

    private final GastSeite seite;

    GastController(GastSeite seite) {
        this.seite = seite;
    }

    @GetMapping("/gast")
    String start(Model model) {
        model.addAttribute("bereiche", seite.bereiche());
        return "gast/start";
    }

    @GetMapping("/gast/{bereich}")
    String bereich(@PathVariable("bereich") String pfad) {
        Bereich bereich = Bereich.vonPfad(pfad)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        return "redirect:/gast#" + seite.anker(bereich);
    }
}
