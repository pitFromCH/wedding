package ch.janaclaudio.hochzeit.gaeste.web;

import ch.janaclaudio.hochzeit.gaeste.service.GaesteVerwaltung;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/**
 * Anzahl Haushalte fuer den Sidebar-Eintrag „Gaeste“ auf allen Seiten unter {@code /admin}
 * (dort nur fuer ADMINISTRATOR erreichbar); sonst {@code null}, das Layout zeigt dann keine Zahl.
 */
@ControllerAdvice
class GaesteSidebar {

    static final String ATTRIBUT = "anzahlHaushalte";

    private final GaesteVerwaltung gaeste;

    GaesteSidebar(GaesteVerwaltung gaeste) {
        this.gaeste = gaeste;
    }

    @ModelAttribute(ATTRIBUT)
    Long anzahlHaushalte(HttpServletRequest request) {
        if (request.getDispatcherType() != DispatcherType.REQUEST) {
            return null;
        }
        String pfad = request.getRequestURI().substring(request.getContextPath().length());
        return pfad.equals("/admin") || pfad.startsWith("/admin/") ? gaeste.anzahl() : null;
    }
}
