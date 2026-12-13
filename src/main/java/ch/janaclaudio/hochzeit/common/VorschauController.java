package ch.janaclaudio.hochzeit.common;

import jakarta.servlet.http.HttpServletRequest;
import java.time.Clock;
import java.util.Map;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.view.RedirectView;

/**
 * Vorschau-Login: Karte im Gaestelook mit einem Passwortfeld, nur DE. {@code POST} laeuft durch
 * Spring Security (CSRF), prueft erst die Sperre, dann das Passwort in konstanter Zeit, setzt
 * das Cookie und leitet auf das gemerkte, kontextrelative Ziel. Bei abgeschaltetem Gate gibt es
 * die Seite nicht (404).
 */
@Controller
public class VorschauController {

    static final String VIEW = "vorschau";

    private final ObjectProvider<VorschauCookie> cookie;
    private final VorschauSperre sperre;
    private final Clock uhr;
    private final String cookiePfad;

    VorschauController(ObjectProvider<VorschauCookie> cookie, VorschauSperre sperre, Clock uhr,
            @Value("${server.servlet.context-path:}") String kontextpfad) {
        this.cookie = cookie;
        this.sperre = sperre;
        this.uhr = uhr;
        this.cookiePfad = SprachKonfiguration.cookiePfad(kontextpfad);
    }

    @GetMapping(VorschauFilter.PFAD)
    ModelAndView seite(@RequestParam(name = VorschauFilter.ZIEL_PARAMETER, required = false) String ziel,
            HttpServletRequest request, CsrfToken csrf) {
        VorschauCookie signierer = aktiv();
        if (signierer.gueltig(VorschauFilter.cookieWert(request), uhr.instant())) {
            return weiter(ziel);
        }
        // Token (und Session) vor dem Rendern erzeugen, nicht erst mitten in der Antwort.
        csrf.getToken();
        return seite(ziel, false, false, HttpStatus.OK);
    }

    @PostMapping(VorschauFilter.PFAD)
    ModelAndView anmelden(@RequestParam(required = false) String passwort,
            @RequestParam(name = VorschauFilter.ZIEL_PARAMETER, required = false) String ziel,
            ServletWebRequest anfrage, CsrfToken csrf) {
        VorschauCookie signierer = aktiv();
        String adresse = anfrage.getRequest().getRemoteAddr();
        csrf.getToken();
        if (!sperre.versuch(adresse)) {
            return seite(ziel, false, true, HttpStatus.TOO_MANY_REQUESTS);
        }
        if (!signierer.passwortStimmt(passwort)) {
            return seite(ziel, true, false, HttpStatus.OK);
        }
        sperre.erfolg(adresse);
        String wert = signierer.signiere(uhr.instant().plus(VorschauCookie.DAUER));
        anfrage.getResponse().addHeader(HttpHeaders.SET_COOKIE, VorschauFilter.setzCookie(wert, cookiePfad).toString());
        return weiter(ziel);
    }

    private VorschauCookie aktiv() {
        VorschauCookie signierer = cookie.getIfAvailable();
        if (signierer == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        return signierer;
    }

    private static ModelAndView seite(String ziel, boolean fehler, boolean gesperrt, HttpStatus status) {
        return new ModelAndView(VIEW, Map.of(
                "ziel", sicheresZiel(ziel),
                "fehler", fehler,
                "gesperrt", gesperrt), status);
    }

    private static ModelAndView weiter(String ziel) {
        RedirectView weiter = new RedirectView(sicheresZiel(ziel), true);
        weiter.setExpandUriTemplateVariables(false);
        weiter.setExposeModelAttributes(false);
        weiter.setPropagateQueryParams(false);
        return new ModelAndView(weiter);
    }

    /**
     * Nur kontextrelative Pfade: beginnt mit {@code /}, kein {@code //}, kein {@code \}, keine
     * Steuer-, Leer- oder Nicht-ASCII-Zeichen (damit auch kein Schema); sonst die Startseite.
     */
    static String sicheresZiel(String ziel) {
        if (ziel == null || !ziel.startsWith("/") || ziel.startsWith("//") || ziel.indexOf('\\') >= 0) {
            return "/";
        }
        for (int i = 0; i < ziel.length(); i++) {
            char c = ziel.charAt(i);
            if (c <= ' ' || c >= 0x7f) {
                return "/";
            }
        }
        return ziel;
    }
}
