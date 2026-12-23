package ch.janaclaudio.hochzeit.zugang.web;

import ch.janaclaudio.hochzeit.common.Anmeldung;
import ch.janaclaudio.hochzeit.common.SicherheitsKonfiguration;
import ch.janaclaudio.hochzeit.common.Sprache;
import ch.janaclaudio.hochzeit.common.SprachKonfiguration;
import ch.janaclaudio.hochzeit.zugang.service.Einloesung;
import ch.janaclaudio.hochzeit.zugang.service.LinkEinloesung;
import ch.janaclaudio.hochzeit.zugang.service.PasswortFehler;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Locale;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * Persoenlicher Link aus der Einladungsmail (Story 3.2) oder nach „Passwort vergessen“ (Story 3.5):
 * {@code GET} zeigt „Passwort setzen“ ({@code guest-login-card}), {@code POST} setzt das Passwort, loest
 * den Link ein, meldet an und leitet auf {@code /gast}, ein Admin-Konto auf {@code /admin}. Ungueltiger
 * Link: 410, gesperrtes Konto: 403, beide als {@code guest-error-page}. Die Seite erscheint in der
 * Profilsprache des Kontos, solange kein {@code ?lang=} gewaehlt ist; das Formular traegt die angezeigte
 * Sprache weiter ({@value #ANZEIGESPRACHE}), damit Fehler in derselben Sprache erscheinen. Das Token
 * kommt nur aus dem Pfad und wird nie geloggt.
 */
@Controller
class LinkController {

    static final String PFAD = "/link/{token}";
    static final String ANZEIGESPRACHE = "anzeigesprache";

    private final LinkEinloesung einloesung;
    private final Anmeldung anmeldung;

    LinkController(LinkEinloesung einloesung, Anmeldung anmeldung) {
        this.einloesung = einloesung;
        this.anmeldung = anmeldung;
    }

    @GetMapping(PFAD)
    String seite(@PathVariable String token, CsrfToken csrf, HttpServletRequest request,
            HttpServletResponse response, Model model) {
        return anzeigen(einloesung.pruefe(token), false, token, null, csrf, request, response, model);
    }

    @PostMapping(PFAD)
    String setzen(@PathVariable String token, @RequestParam(required = false) String passwort,
            @RequestParam(required = false) String wiederholung,
            @RequestParam(name = ANZEIGESPRACHE, required = false) String anzeigesprache, CsrfToken csrf,
            HttpServletRequest request, HttpServletResponse response, Model model) {
        Einloesung ergebnis;
        boolean erneut = false;
        try {
            ergebnis = einloesung.einloesen(token, passwort, wiederholung);
        } catch (OptimisticLockingFailureException e) {
            // Konto gleichzeitig geaendert (z. B. gesperrt): nichts gespeichert, Zustand neu lesen und,
            // falls der Link noch gilt, um erneute Eingabe bitten.
            ergebnis = einloesung.pruefe(token);
            erneut = true;
        }
        if (ergebnis.stand() == Einloesung.Stand.EINGELOEST) {
            anmeldung.anmelden(ergebnis.benutzer(), request, response);
            // Die Startseite erscheint in derselben Sprache wie die Link-Seite.
            Sprache gewaehlt = sprache(anzeigesprache);
            SprachKonfiguration.merke(request, response, gewaehlt != null ? gewaehlt : ergebnis.sprache());
            return "redirect:" + SicherheitsKonfiguration.startseite(ergebnis.benutzer().getAuthorities());
        }
        return anzeigen(ergebnis, erneut, token, sprache(anzeigesprache), csrf, request, response, model);
    }

    private static String anzeigen(Einloesung ergebnis, boolean erneut, String token, Sprache gewaehlt, CsrfToken csrf,
            HttpServletRequest request, HttpServletResponse response, Model model) {
        if (ergebnis.stand() == Einloesung.Stand.UNGUELTIG) {
            response.setStatus(HttpStatus.GONE.value());
            return "link/ungueltig";
        }
        Sprache sprache = SprachKonfiguration.zeigeInSprache(request,
                gewaehlt != null ? gewaehlt : ergebnis.sprache());
        model.addAttribute("sprache", sprache);
        if (ergebnis.stand() == Einloesung.Stand.GESPERRT) {
            response.setStatus(HttpStatus.FORBIDDEN.value());
            return "link/gesperrt";
        }
        // Token (und Session) vor dem Rendern erzeugen, nicht erst mitten in der Antwort.
        csrf.getToken();
        model.addAttribute("token", token);
        model.addAttribute("zuKurz", ergebnis.fehler().contains(PasswortFehler.ZU_KURZ));
        model.addAttribute("zuLang", ergebnis.fehler().contains(PasswortFehler.ZU_LANG));
        model.addAttribute("ungleich", ergebnis.fehler().contains(PasswortFehler.UNGLEICH));
        model.addAttribute("erneut", erneut);
        return "link/passwort-setzen";
    }

    private static Sprache sprache(String code) {
        return code == null ? null : Sprache.von(Locale.forLanguageTag(code.strip())).orElse(null);
    }
}
