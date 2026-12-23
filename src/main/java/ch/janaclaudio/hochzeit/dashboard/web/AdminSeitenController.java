package ch.janaclaudio.hochzeit.dashboard.web;

import ch.janaclaudio.hochzeit.versand.service.Massenversand;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Admin-Bereich: Uebersicht und die Seiten der Sidebar als Platzhalter mit Empty State.
 * Folgestories ersetzen ihren Eintrag durch einen eigenen Controller ({@code /admin/gaeste}: gaeste.web).
 */
@Controller
public class AdminSeitenController {

    static final String VORLAGE = "admin/platzhalter";

    private final Massenversand massenversand;

    AdminSeitenController(Massenversand massenversand) {
        this.massenversand = massenversand;
    }

    /** Waehrend eines Massenlaufs mit Hinweis und Link zum Fortschritt. */
    @GetMapping("/admin")
    String uebersicht(Model model) {
        model.addAttribute("versandLaeuft", massenversand.laeuft());
        return seite("uebersicht", model);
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
