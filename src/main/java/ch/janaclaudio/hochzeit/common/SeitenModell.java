package ch.janaclaudio.hochzeit.common;

import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Locale;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/**
 * Modellwerte fuer beide Layouts, auch auf Fehlerseiten (der {@code BasicErrorController}
 * ist ein normaler Controller): aktive Sprache, alle Sprachen und der aktuelle Pfad fuer
 * die Links des Sprachumschalters.
 */
@ControllerAdvice
public class SeitenModell {

    @ModelAttribute("sprache")
    Sprache sprache(Locale locale) {
        return Sprache.von(locale).orElse(Sprache.STANDARD);
    }

    @ModelAttribute("sprachen")
    List<Sprache> sprachen() {
        return List.of(Sprache.values());
    }

    /**
     * Pfad der angezeigten Seite ohne Kontextpfad, fuer {@code @{...}}. Auf Fehlerseiten ist
     * das die urspruenglich aufgerufene Adresse, nicht {@code /error}.
     */
    @ModelAttribute("aktuellerPfad")
    String aktuellerPfad(HttpServletRequest request) {
        Object fehlerUri = request.getAttribute(RequestDispatcher.ERROR_REQUEST_URI);
        String uri = fehlerUri instanceof String s ? s : request.getRequestURI();
        return pfadOhneKontext(uri, request.getContextPath());
    }

    /**
     * Entfernt den Kontextpfad und faltet mehrfache Schraegstriche, damit {@code @{...}} nie
     * eine host-relative Adresse ({@code //host}) erzeugt.
     */
    static String pfadOhneKontext(String uri, String kontextpfad) {
        String pfad = uri == null ? "/" : uri;
        if (kontextpfad != null && !kontextpfad.isEmpty() && pfad.startsWith(kontextpfad)) {
            pfad = pfad.substring(kontextpfad.length());
        }
        // Browser behandeln "\" wie "/": "/\host" waere sonst ebenfalls host-relativ.
        pfad = pfad.replace('\\', '/').replaceAll("/{2,}", "/");
        return pfad.startsWith("/") ? pfad : "/" + pfad;
    }
}
