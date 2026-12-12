package ch.janaclaudio.hochzeit.dashboard.web;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Admin-Bereich: Uebersicht und die Seiten der Sidebar als Platzhalter mit Empty State.
 * Folgestories ersetzen ihren Eintrag durch einen eigenen Controller.
 */
@Controller
public class AdminSeitenController {

    static final String VORLAGE = "admin/platzhalter";

    @GetMapping("/admin")
    String uebersicht(Model model) {
        return seite("uebersicht", model);
    }

    @GetMapping("/admin/gaeste")
    String gaeste(Model model) {
        return seite("gaeste", model);
    }

    @GetMapping("/admin/rueckmeldungen")
    String rueckmeldungen(Model model) {
        return seite("rueckmeldungen", model);
    }

    @GetMapping("/admin/wunschliste")
    String wunschliste(Model model) {
        return seite("wunschliste", model);
    }

    @GetMapping("/admin/fotos")
    String fotos(Model model) {
        return seite("fotos", model);
    }

    @GetMapping("/admin/rundmail")
    String rundmail(Model model) {
        return seite("rundmail", model);
    }

    @GetMapping("/admin/einstellungen")
    String einstellungen(Model model) {
        return seite("einstellungen", model);
    }

    /** Aktiver Sidebar-Eintrag und Message-Schluessel des Titels. */
    private static String seite(String eintrag, Model model) {
        model.addAttribute("aktiv", eintrag);
        model.addAttribute("titelSchluessel", "admin.nav." + eintrag);
        return VORLAGE;
    }
}
