package ch.janaclaudio.hochzeit.inhalte.web;

import ch.janaclaudio.hochzeit.inhalte.service.GastSeite;
import ch.janaclaudio.hochzeit.rueckmeldung.service.RueckmeldungGeschlossenException;
import ch.janaclaudio.hochzeit.rueckmeldung.service.RueckmeldungKonfliktException;
import ch.janaclaudio.hochzeit.rueckmeldung.service.RueckmeldungUngueltigException;
import ch.janaclaudio.hochzeit.rueckmeldung.service.RueckmeldungVerwaltung;
import org.springframework.stereotype.Controller;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Nimmt das Formular der Sektion „Rueckmeldung“ an. Jede Antwort ist ein Redirect zur Sektion der Startseite, auch bei
 * Fehlern: Eingaben und Fehler (als Message-Schluessel) gehen per Flash mit. So springt der Browser zur Sektion, und
 * der Sprachumschalter behaelt eine gueltige Adresse.
 *
 * <p>Jeder Fehlschlag setzt {@code rueckmeldungNichtGespeichert}. Die Sektion zeigt das nur, wenn der Anmeldeschluss
 * vorbei ist, dort anstelle von Feldfehlern und Konfliktmeldung.
 */
@Controller
@RequestMapping("/gast/rueckmeldung")
class RueckmeldungController {

    private static final String NICHT_GESPEICHERT = "rueckmeldungNichtGespeichert";

    private final RueckmeldungVerwaltung rueckmeldungen;
    private final GastSeite seite;

    RueckmeldungController(RueckmeldungVerwaltung rueckmeldungen, GastSeite seite) {
        this.rueckmeldungen = rueckmeldungen;
        this.seite = seite;
    }

    /** Nach abgelaufener Session fuehrt der Login auf die Adresse des Formulars zurueck: weiter zur Sektion. */
    @GetMapping
    String zurSektion() {
        return "redirect:/#" + seite.rueckmeldungAnker();
    }

    @PostMapping
    String speichern(@ModelAttribute(RueckmeldungFormular.NAME) RueckmeldungFormular formular, BindingResult bindung,
            RedirectAttributes flash) {
        String sektion = zurSektion();
        if (bindung.hasFieldErrors("version")) {
            // Nach dem Anmeldeschluss zeigt die Sektion statt des Konflikts den Hinweis.
            flash.addFlashAttribute("rueckmeldungKonflikt", true);
            flash.addFlashAttribute(NICHT_GESPEICHERT, true);
            return sektion;
        }
        try {
            rueckmeldungen.speichern(formular.eingabe());
            flash.addFlashAttribute("rueckmeldungGespeichert", true);
        } catch (RueckmeldungUngueltigException e) {
            e.offeneAnlaesse().forEach(anlass -> bindung.rejectValue("antworten[" + anlass.name() + "]",
                    "rueckmeldung.fehler.anlass"));
            if (e.personenUngueltig()) {
                bindung.rejectValue("personen", "rueckmeldung.fehler.personen");
            }
            if (e.bemerkungZuLang()) {
                bindung.rejectValue("bemerkung", "rueckmeldung.fehler.bemerkung");
            }
            flash.addFlashAttribute(RueckmeldungFormular.NAME, formular);
            flash.addFlashAttribute(BindingResult.MODEL_KEY_PREFIX + RueckmeldungFormular.NAME, bindung);
            flash.addFlashAttribute(NICHT_GESPEICHERT, true);
        } catch (RueckmeldungKonfliktException e) {
            // Bewusst ohne Eingaben: Die Sektion zeigt den gespeicherten Stand mit dessen Version.
            flash.addFlashAttribute("rueckmeldungKonflikt", true);
            flash.addFlashAttribute(NICHT_GESPEICHERT, true);
        } catch (RueckmeldungGeschlossenException e) {
            flash.addFlashAttribute(NICHT_GESPEICHERT, true);
        }
        return sektion;
    }
}
