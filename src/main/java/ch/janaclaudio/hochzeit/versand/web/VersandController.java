package ch.janaclaudio.hochzeit.versand.web;

import ch.janaclaudio.hochzeit.versand.service.AbbruchErgebnis;
import ch.janaclaudio.hochzeit.versand.service.ErneutErgebnis;
import ch.janaclaudio.hochzeit.versand.service.Massenversand;
import java.util.Locale;
import org.springframework.context.MessageSource;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Fortschritt des laufenden, sonst des letzten Massenlaufs: Seite und JSON zum Nachladen, dazu „Versand
 * abbrechen“ (Bestaetigung als eigene Seite ohne JavaScript) und „Erneut senden“ (sofort, ohne Rueckfrage).
 * Gemeinsam fuer alle Massenmails. {@code /api/**} verlangt nur eine Anmeldung; ADMINISTRATOR prueft
 * {@link Massenversand}. Flash: {@code meldung}, {@code hinweis} oder {@code fehler}.
 */
@Controller
class VersandController {

    static final String PFAD = "/admin/versand";
    static final String SEITE = "versand/fortschritt";
    static final String ABBRECHEN = "versand/abbrechen";
    private static final String ZUM_FORTSCHRITT = "redirect:" + PFAD;

    private final Massenversand massenversand;
    private final FortschrittTexte texte;
    private final MessageSource meldungen;

    VersandController(Massenversand massenversand, FortschrittTexte texte, MessageSource meldungen) {
        this.massenversand = massenversand;
        this.texte = texte;
        this.meldungen = meldungen;
    }

    @GetMapping(PFAD)
    String seite(Model model, Locale locale) {
        model.addAttribute("fortschritt", antwort(locale));
        return SEITE;
    }

    @GetMapping("/api/versand/fortschritt")
    @ResponseBody
    FortschrittAntwort json(Locale locale) {
        return antwort(locale);
    }

    /** Rueckfrage mit der Zahl der Empfaenger, die nichts mehr bekaemen; ohne offene direkt zum Fortschritt. */
    @GetMapping(PFAD + "/{id:[0-9]+}/abbrechen")
    String abbrechenBestaetigen(@PathVariable long id, Model model, RedirectAttributes flash, Locale locale) {
        int offene = massenversand.offeneImLauf(id);
        if (offene == 0) {
            flash.addFlashAttribute("hinweis",
                    text("admin.versand.abbrechen." + massenversand.nichtsAbzubrechen(id).name(), locale));
            return ZUM_FORTSCHRITT;
        }
        model.addAttribute("id", id);
        model.addAttribute("offene", offene);
        return ABBRECHEN;
    }

    /** Bricht genau den bestaetigten Lauf ab; das Ergebnis zeigt der Fortschritt. */
    @PostMapping(PFAD + "/{id:[0-9]+}/abbrechen")
    String abbrechen(@PathVariable long id, RedirectAttributes flash, Locale locale) {
        AbbruchErgebnis ergebnis = massenversand.abbrechen(id);
        if (ergebnis != AbbruchErgebnis.ABGEBROCHEN) {
            flash.addFlashAttribute("hinweis", text("admin.versand.abbrechen." + ergebnis.name(), locale));
        }
        return ZUM_FORTSCHRITT;
    }

    /** Sendet die fehlgeschlagene Mail sofort nochmals; der Flash zeigt den echten Ausgang. */
    @PostMapping(PFAD + "/auftrag/{id:[0-9]+}/erneut-senden")
    String erneutSenden(@PathVariable long id, RedirectAttributes flash, Locale locale) {
        ErneutErgebnis ergebnis = massenversand.erneutSenden(id);
        String name = ergebnis.anzeigename();
        switch (ergebnis.art()) {
            case GESENDET -> flash.addFlashAttribute("meldung",
                    text("admin.versand.erneut.gesendet." + ergebnis.typ(), locale, name));
            case NOCH_UNTERWEGS, IM_LAUF -> flash.addFlashAttribute("hinweis",
                    text("admin.versand.erneut." + ergebnis.art().name(), locale, name));
            case NICHT_GESENDET -> {
                String grund = texte.grund(ergebnis.grund(), locale);
                flash.addFlashAttribute("fehler", name == null
                        ? text("admin.versand.erneut.ohne-gast", locale, grund)
                        : text("admin.versand.erneut.fehlgeschlagen." + ergebnis.typ(), locale, name, grund));
            }
        }
        return ZUM_FORTSCHRITT;
    }

    private FortschrittAntwort antwort(Locale locale) {
        return massenversand.fortschritt().map(f -> texte.antwort(f, locale)).orElse(FortschrittAntwort.KEIN_LAUF);
    }

    private String text(String schluessel, Locale locale, Object... argumente) {
        return meldungen.getMessage(schluessel, argumente, locale);
    }
}
