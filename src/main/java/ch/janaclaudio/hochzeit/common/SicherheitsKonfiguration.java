package ch.janaclaudio.hochzeit.common;

import jakarta.servlet.DispatcherType;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Arrays;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.hierarchicalroles.RoleHierarchy;
import org.springframework.security.access.hierarchicalroles.RoleHierarchyImpl;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.core.session.SessionRegistryImpl;
import org.springframework.security.web.session.HttpSessionEventPublisher;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.DefaultRedirectStrategy;
import org.springframework.security.web.RedirectStrategy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.access.AccessDeniedHandlerImpl;
import org.springframework.security.web.authentication.SavedRequestAwareAuthenticationSuccessHandler;
import org.springframework.security.web.csrf.CsrfFilter;
import org.springframework.security.web.csrf.MissingCsrfTokenException;
import org.springframework.security.web.firewall.HttpStatusRequestRejectedHandler;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy;
import org.springframework.security.web.firewall.RequestRejectedHandler;

/**
 * Spring Security: Form-Login unter {@code /login} (Felder {@code email}, {@code passwort}),
 * Logout nur per POST mit CSRF, URL-Regeln, Security-Header (CSP, Referrer-Policy, kein HSTS)
 * und {@link RoleHierarchy} aus {@link Rolle}. Das Vorschau-Gate laeuft als eigener Filter davor
 * ({@link VorschauKonfiguration}); {@code /vorschau} ist hier offen, POST braucht CSRF.
 *
 * <p>Kennt nur die Beans {@code UserDetailsService} (aus zugang) und {@link PasswordEncoder};
 * {@code common} importiert keinen Fachbereich. Nicht aufgefuehrte Pfade sind offen, damit
 * unbekannte Adressen 404 bleiben; dass jede Controller-Route klassifiziert ist, prueft der
 * Rollenmatrix-Test.
 *
 * <p>Services pruefen zusaetzlich per {@code @PreAuthorize} ({@link EnableMethodSecurity}). Alle
 * Sessions stehen in der {@link SessionRegistry} (Principal-Name = E-Mail), damit ein Bereich die
 * Sessions eines Kontos beenden kann (z. B. nach einer Rollenaenderung); eine beendete Session
 * fuehrt beim naechsten Aufruf zum Login.
 */
@Configuration(proxyBeanMethods = false)
@EnableMethodSecurity
public class SicherheitsKonfiguration {

    static final String LOGIN = "/login";
    static final String LOGIN_FEHLER = "/login?fehler";
    static final String LOGIN_ABGEMELDET = "/login?abgemeldet";
    static final String ADMIN_START = "/admin";
    static final String LOGOUT = "/logout";
    static final String CSRF_PARAMETER = "_csrf";

    @Bean
    SecurityFilterChain sicherheitsKette(HttpSecurity http, SessionRegistry sessionRegistry) throws Exception {
        http
                .authorizeHttpRequests(regeln -> regeln
                        .dispatcherTypeMatchers(DispatcherType.ERROR, DispatcherType.FORWARD).permitAll()
                        .requestMatchers("/admin/**").hasRole(Rolle.ADMINISTRATOR.name())
                        .requestMatchers("/gast/**", "/api/**").authenticated()
                        .requestMatchers("/", LOGIN, VorschauFilter.PFAD, "/datenschutz", "/impressum", "/error",
                                "/css/**", "/js/**", "/img/**", "/vendor/**").permitAll()
                        .anyRequest().permitAll())
                .formLogin(login -> login
                        .loginPage(LOGIN)
                        .usernameParameter("email")
                        .passwordParameter("passwort")
                        .failureUrl(LOGIN_FEHLER)
                        .successHandler(new ZielNachRolle())
                        .permitAll())
                .logout(logout -> logout
                        .logoutUrl(LOGOUT)
                        .logoutSuccessUrl(LOGIN_ABGEMELDET)
                        .permitAll())
                .sessionManagement(session -> session
                        .maximumSessions(-1)
                        .sessionRegistry(sessionRegistry)
                        .expiredUrl(LOGIN))
                .exceptionHandling(fehler -> fehler.accessDeniedHandler(new AbgelaufenesFormular()))
                // Zu grosse Uploads vor dem CSRF-Filter abfangen (sonst Tomcats 413-Seite).
                .addFilterBefore(new UploadGrenzeFilter(), CsrfFilter.class)
                // nosniff und Cache-Control no-store (nur wenn die Antwort keins setzt, Assets behalten
                // ihre 365 Tage) sind Standard. Kein HSTS: Es gaelte fuer alle Ports des Hosts und
                // braeche den Platzhalter per HTTP auf :8085 (docs/betrieb.md).
                .headers(header -> header
                        .contentSecurityPolicy(csp -> csp.policyDirectives(SicherheitsHeaderFilter.CSP))
                        .referrerPolicy(referrer -> referrer.policy(ReferrerPolicy.STRICT_ORIGIN_WHEN_CROSS_ORIGIN))
                        .httpStrictTransportSecurity(hsts -> hsts.disable()));
        return http.build();
    }

    /** Sessions im Arbeitsspeicher (eine App-Instanz). */
    @Bean
    SessionRegistry sessionRegistry() {
        return new SessionRegistryImpl();
    }

    /** Meldet Session-Ende an die {@link SessionRegistry} (als Servlet-Listener registriert). */
    @Bean
    static HttpSessionEventPublisher sessionEreignisse() {
        return new HttpSessionEventPublisher();
    }

    /** ADMINISTRATOR steht ueber allen anderen Rollen, erzeugt aus {@link Rolle#values()}. */
    @Bean
    static RoleHierarchy rollenHierarchie() {
        String[] andere = Arrays.stream(Rolle.values())
                .filter(rolle -> rolle != Rolle.ADMINISTRATOR)
                .map(Rolle::name)
                .toArray(String[]::new);
        return RoleHierarchyImpl.withDefaultRolePrefix()
                .role(Rolle.ADMINISTRATOR.name()).implies(andere)
                .build();
    }

    /**
     * Von der Firewall abgelehnte Adressen (z. B. {@code //host/x}) wie unbekannte Pfade: 404
     * mit Gaeste-Fehlerseite statt 400. Die Firewall selbst bleibt unveraendert streng.
     */
    @Bean
    RequestRejectedHandler abgelehnteAnfrage() {
        return new HttpStatusRequestRejectedHandler(HttpStatus.NOT_FOUND.value());
    }

    /** Hashes mit Praefix, Standard {@code {bcrypt}}. */
    @Bean
    PasswordEncoder passwortEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }

    /**
     * Abgelaufene Session: Das Formular traegt noch ein CSRF-Token, die Session dazu fehlt aber
     * ({@link MissingCsrfTokenException}). Login fuehrt dann zurueck auf {@code /login}, Logout auf
     * {@code /login?abgemeldet}, das Vorschau-Formular auf {@code /vorschau} statt auf die 403-Seite.
     * Ohne {@code _csrf}-Parameter und in allen anderen Faellen bleibt es bei 403.
     */
    static class AbgelaufenesFormular implements AccessDeniedHandler {

        private final AccessDeniedHandler standard = new AccessDeniedHandlerImpl();
        private final RedirectStrategy weiterleitung = new DefaultRedirectStrategy();

        @Override
        public void handle(HttpServletRequest request, HttpServletResponse response,
                AccessDeniedException ausnahme) throws IOException, ServletException {
            String ziel = ausnahme instanceof MissingCsrfTokenException
                    && "POST".equals(request.getMethod())
                    && request.getParameter(CSRF_PARAMETER) != null
                    ? zielFuer(request) : null;
            if (ziel == null) {
                standard.handle(request, response, ausnahme);
                return;
            }
            weiterleitung.sendRedirect(request, response, ziel);
        }

        private static String zielFuer(HttpServletRequest request) {
            String pfad = request.getRequestURI().substring(request.getContextPath().length());
            return switch (pfad) {
                case LOGIN -> LOGIN;
                case LOGOUT -> LOGIN_ABGEMELDET;
                case VorschauFilter.PFAD -> VorschauFilter.PFAD;
                default -> null;
            };
        }
    }

    /**
     * Nach dem Login zur gespeicherten Zielseite; ohne Zielseite ADMINISTRATOR nach
     * {@code /admin}, alle anderen nach {@code /}.
     */
    static class ZielNachRolle extends SavedRequestAwareAuthenticationSuccessHandler {

        private static final String ADMIN_AUTHORITY = "ROLE_" + Rolle.ADMINISTRATOR.name();

        @Override
        protected String determineTargetUrl(HttpServletRequest request, HttpServletResponse response,
                Authentication authentication) {
            boolean admin = authentication.getAuthorities().stream()
                    .anyMatch(a -> ADMIN_AUTHORITY.equals(a.getAuthority()));
            return admin ? ADMIN_START : super.determineTargetUrl(request, response, authentication);
        }
    }
}
