package ch.janaclaudio.hochzeit.common;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.List;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.context.SecurityContextHolderStrategy;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.web.authentication.session.ChangeSessionIdAuthenticationStrategy;
import org.springframework.security.web.authentication.session.CompositeSessionAuthenticationStrategy;
import org.springframework.security.web.authentication.session.RegisterSessionAuthenticationStrategy;
import org.springframework.security.web.authentication.session.SessionAuthenticationStrategy;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfAuthenticationStrategy;
import org.springframework.security.web.csrf.HttpSessionCsrfTokenRepository;
import org.springframework.stereotype.Component;

/**
 * Programmatische Anmeldung (z. B. nach dem Passwort-Setzen ueber den Magic Link), mit denselben
 * Schritten wie der Form-Login: neue Session-ID (Schutz vor Session-Fixation), Registrierung in der
 * {@link SessionRegistry} (damit Sperre und Rollenwechsel die Session beenden), neues CSRF-Token und
 * SecurityContext in der Session.
 */
@Component
public class Anmeldung {

    private final SecurityContextHolderStrategy kontexte = SecurityContextHolder.getContextHolderStrategy();
    private final SecurityContextRepository ablage = new HttpSessionSecurityContextRepository();
    private final SessionAuthenticationStrategy sitzung;

    Anmeldung(SessionRegistry sessionRegistry) {
        this.sitzung = new CompositeSessionAuthenticationStrategy(List.of(
                new ChangeSessionIdAuthenticationStrategy(),
                new RegisterSessionAuthenticationStrategy(sessionRegistry),
                new CsrfAuthenticationStrategy(new HttpSessionCsrfTokenRepository())));
    }

    /** Meldet {@code benutzer} (Principal wie beim Form-Login, ohne Passwort) in dieser Anfrage an. */
    public void anmelden(UserDetails benutzer, HttpServletRequest request, HttpServletResponse response) {
        Authentication anmeldung = UsernamePasswordAuthenticationToken.authenticated(benutzer, null,
                benutzer.getAuthorities());
        // Ohne bestehende Session ueberspringt die Fixation-Strategie den Wechsel; dann neu anlegen.
        request.getSession();
        sitzung.onAuthentication(anmeldung, request, response);
        SecurityContext kontext = kontexte.createEmptyContext();
        kontext.setAuthentication(anmeldung);
        kontexte.setContext(kontext);
        ablage.saveContext(kontext, request, response);
    }
}
