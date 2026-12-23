package ch.janaclaudio.hochzeit.versand.web;

import ch.janaclaudio.hochzeit.versand.service.Massenversand;
import java.util.Locale;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ResponseBody;

/**
 * Fortschritt des laufenden, sonst des letzten Massenlaufs: Seite und JSON zum Nachladen. Gemeinsam fuer
 * alle Massenmails. {@code /api/**} verlangt nur eine Anmeldung; ADMINISTRATOR prueft {@link Massenversand}.
 */
@Controller
class VersandController {

    static final String SEITE = "versand/fortschritt";

    private final Massenversand massenversand;
    private final FortschrittTexte texte;

    VersandController(Massenversand massenversand, FortschrittTexte texte) {
        this.massenversand = massenversand;
        this.texte = texte;
    }

    @GetMapping("/admin/versand")
    String seite(Model model, Locale locale) {
        model.addAttribute("fortschritt", antwort(locale));
        return SEITE;
    }

    @GetMapping("/api/versand/fortschritt")
    @ResponseBody
    FortschrittAntwort json(Locale locale) {
        return antwort(locale);
    }

    private FortschrittAntwort antwort(Locale locale) {
        return massenversand.fortschritt().map(f -> texte.antwort(f, locale)).orElse(FortschrittAntwort.KEIN_LAUF);
    }
}
