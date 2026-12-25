package ch.janaclaudio.hochzeit.common;

import jakarta.servlet.DispatcherType;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.Arrays;
import java.util.Collection;
import java.util.Map;
import java.util.regex.Pattern;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.hierarchicalroles.RoleHierarchy;
import org.springframework.security.access.hierarchicalroles.RoleHierarchyImpl;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.core.session.SessionRegistryImpl;
import org.springframework.security.web.session.HttpSessionEventPublisher;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.DefaultRedirectStrategy;
import org.springframework.security.web.RedirectStrategy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.access.AccessDeniedHandlerImpl;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.security.web.authentication.ExceptionMappingAuthenticationFailureHandler;
import org.springframework.security.web.authentication.SavedRequestAwareAuthenticationSuccessHandler;
import org.springframework.security.web.csrf.CsrfException;
import org.springframework.security.web.csrf.CsrfFilter;
import org.springframework.security.web.csrf.MissingCsrfTokenException;
import org.springframework.security.web.firewall.HttpStatusRequestRejectedHandler;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy;
import org.springframework.security.web.firewall.RequestRejectedHandler;
import org.springframework.web.servlet.LocaleResolver;

/**
 * Spring Security: Form-Login unter {@code /login} (Felder {@code email}, {@code passwort}),
 * Logout nur per POST mit CSRF, URL-Regeln, Security-Header (CSP, Referrer-Policy, kein HSTS)
 * und {@link RoleHierarchy} aus {@link Rolle}. Das Vorschau-Gate laeuft als eigener Filter davor
 * ({@link VorschauKonfiguration}); {@code /vorschau} ist hier offen, POST braucht CSRF.
 *
 * <p>Kennt nur die Beans {@code AuthenticationProvider} (aus zugang) und {@link PasswordEncoder};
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
    static final String LOGIN_WARTEZEIT = "/login?wartezeit";
    static final String LOGIN_GESPERRT = "/login?gesperrt";
    static final String LOGIN_ABGEMELDET = "/login?abgemeldet";
    static final String LOGIN_ABGELAUFEN = "/login?abgelaufen";
    static final String ADMIN_START = "/admin";
    /** Startziel der Gaeste nach Login und Passwort-Setzen: die gemeinsame Startseite. */
    static final String GAST_START = "/";
    /** Pfad-Praefix der angemeldeten Gaeste; {@code /gast} selbst fuehrt auf die Startseite. */
    static final String GAST_BEREICH = "/gast";
    static final String LINK = "/link";
    public static final String PASSWORT_VERGESSEN = "/passwort-vergessen";
    /** Session-/Request-Attribut: gepruefte Formularseite fuer nach dem Login (Pfad ohne Kontext). */
    static final String ZIEL_NACH_LOGIN = SicherheitsKonfiguration.class.getName() + ".ZIEL_NACH_LOGIN";
    static final String LOGOUT = "/logout";
    static final String CSRF_PARAMETER = "_csrf";
    private static final String ADMIN_AUTHORITY = "ROLE_" + Rolle.ADMINISTRATOR.name();

    @Bean
    SecurityFilterChain sicherheitsKette(HttpSecurity http, SessionRegistry sessionRegistry,
            LocaleResolver sprachen) throws Exception {
        http
                .authorizeHttpRequests(regeln -> regeln
                        .dispatcherTypeMatchers(DispatcherType.ERROR, DispatcherType.FORWARD).permitAll()
                        .requestMatchers("/admin/**").hasRole(Rolle.ADMINISTRATOR.name())
                        .requestMatchers(GAST_BEREICH + "/**", "/api/**").authenticated()
                        .requestMatchers("/", LOGIN, PASSWORT_VERGESSEN, VorschauFilter.PFAD, "/datenschutz",
                                "/impressum", "/error", "/css/**", "/js/**", "/img/**", "/vendor/**").permitAll()
                        .anyRequest().permitAll())
                .formLogin(login -> login
                        .loginPage(LOGIN)
                        .usernameParameter("email")
                        .passwordParameter("passwort")
                        .failureHandler(loginFehler())
                        .successHandler(new ZielNachRolle(sprachen))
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

    /** Zurueck zur Login-Seite, je nach Ausnahme mit eigener Meldung ({@link LoginController}). */
    private static AuthenticationFailureHandler loginFehler() {
        ExceptionMappingAuthenticationFailureHandler handler = new ExceptionMappingAuthenticationFailureHandler();
        handler.setDefaultFailureUrl(LOGIN_FEHLER);
        handler.setExceptionMappings(Map.of(
                LoginWartezeitException.class.getName(), LOGIN_WARTEZEIT,
                LockedException.class.getName(), LOGIN_GESPERRT));
        return handler;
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
     * {@code /login?abgemeldet}, das Vorschau-Formular auf {@code /vorschau}, „Passwort vergessen“ auf
     * {@code /passwort-vergessen} und ein Formular unter
     * {@code /admin} bzw. {@code /gast} auf {@code /login?abgelaufen} statt auf die 403-Seite. Ein
     * POST auf {@code /link/{token}} fuehrt bei jedem CSRF-Fehler (abgelaufene Session, fehlendes oder
     * falsches Token) zurueck auf dieselbe Link-Seite. Die POST-Aktion selbst wird nie ausgefuehrt.
     *
     * <p>Fuer {@code /login?abgelaufen} merkt sich die (neue) Session die Formularseite aus dem
     * {@code Referer}, falls sie geprueft ist ({@link #gepruefterReferer}); {@link ZielNachRolle}
     * fuehrt nach dem Login dorthin. Formulare der Gaeste stehen auf der Startseite und senden an eine Adresse
     * unter {@code /gast}, die per GET zu ihrer Sektion fuehrt: Von dort merkt sie sich diese Adresse.
     * Query und Fragment des {@code Referer} (z. B. {@code ?filter=gesperrt}) werden bewusst verworfen, es zaehlt
     * nur der Pfad. Ohne {@code _csrf}-Parameter, unter {@code /api}, auf oeffentlichen Pfaden und in allen anderen
     * Faellen bleibt es bei 403.
     */
    static class AbgelaufenesFormular implements AccessDeniedHandler {

        private static final Pattern SICHERER_PFAD = Pattern.compile("(/[A-Za-z0-9._~-]+)+");
        /** Link-Seite mit Token (Base64url), ohne weitere Segmente. */
        private static final Pattern LINK_SEITE = Pattern.compile(LINK + "/[A-Za-z0-9_-]{1,128}");

        private final AccessDeniedHandler standard = new AccessDeniedHandlerImpl();
        private final RedirectStrategy weiterleitung = new DefaultRedirectStrategy();

        @Override
        public void handle(HttpServletRequest request, HttpServletResponse response,
                AccessDeniedException ausnahme) throws IOException, ServletException {
            String ziel = null;
            if ("POST".equals(request.getMethod())) {
                String linkSeite = linkSeite(request);
                if (linkSeite != null && ausnahme instanceof CsrfException) {
                    ziel = linkSeite;
                } else if (ausnahme instanceof MissingCsrfTokenException
                        && request.getParameter(CSRF_PARAMETER) != null) {
                    ziel = zielFuer(request);
                }
            }
            if (ziel == null) {
                standard.handle(request, response, ausnahme);
                return;
            }
            if (LOGIN_ABGELAUFEN.equals(ziel)) {
                merkeFormularseite(request);
            }
            weiterleitung.sendRedirect(request, response, ziel);
        }

        /** Pfad der Link-Seite ohne Kontext, wenn die Anfrage dorthin geht, sonst {@code null}. */
        private static String linkSeite(HttpServletRequest request) {
            String pfad = request.getRequestURI().substring(request.getContextPath().length());
            return LINK_SEITE.matcher(pfad).matches() ? pfad : null;
        }

        private static String zielFuer(HttpServletRequest request) {
            String pfad = request.getRequestURI().substring(request.getContextPath().length());
            return switch (pfad) {
                case LOGIN -> LOGIN;
                case LOGOUT -> LOGIN_ABGEMELDET;
                case VorschauFilter.PFAD -> VorschauFilter.PFAD;
                case PASSWORT_VERGESSEN -> PASSWORT_VERGESSEN;
                default -> imBereich(pfad, ADMIN_START) || imBereich(pfad, GAST_BEREICH) ? LOGIN_ABGELAUFEN : null;
            };
        }

        private static void merkeFormularseite(HttpServletRequest request) {
            String formularseite = gepruefterReferer(request);
            if (formularseite == null) {
                formularseite = gastFormularDerStartseite(request);
            }
            if (formularseite != null) {
                request.getSession().setAttribute(ZIEL_NACH_LOGIN, formularseite);
                return;
            }
            HttpSession session = request.getSession(false);
            if (session != null) {
                session.removeAttribute(ZIEL_NACH_LOGIN);
            }
        }

        /**
         * Pfad der Formularseite (ohne Kontextpfad und Query) aus dem {@code Referer}, nur wenn er
         * auf denselben Host zeigt und unter Kontextpfad + {@code /admin} bzw. {@code /gast} liegt,
         * ohne {@code .}/{@code ..}-Segmente und ohne kodierte Zeichen; sonst {@code null}.
         */
        static String gepruefterReferer(HttpServletRequest request) {
            String pfad = refererImApp(request);
            return pfad != null && sicherImBereich(pfad, ADMIN_START, GAST_BEREICH) ? pfad : null;
        }

        /** Eigene Adresse der Anfrage unter {@code /gast}, wenn sie von der Startseite kommt, sonst {@code null}. */
        static String gastFormularDerStartseite(HttpServletRequest request) {
            String pfad = request.getRequestURI().substring(request.getContextPath().length());
            return GAST_START.equals(refererImApp(request)) && sicherImBereich(pfad, GAST_BEREICH) ? pfad : null;
        }

        /** Ungepruefter Pfad des {@code Referer} ohne Kontextpfad und Query, nur vom selben Host, sonst {@code null}. */
        private static String refererImApp(HttpServletRequest request) {
            String referer = request.getHeader(HttpHeaders.REFERER);
            if (referer == null) {
                return null;
            }
            URI uri;
            try {
                uri = new URI(referer);
            } catch (URISyntaxException e) {
                return null;
            }
            if (!("http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme()))
                    || uri.getRawUserInfo() != null
                    || uri.getHost() == null || !uri.getHost().equalsIgnoreCase(request.getServerName())) {
                return null;
            }
            String pfad = uri.getRawPath();
            String kontext = request.getContextPath();
            if (pfad == null || !pfad.startsWith(kontext + "/")) {
                return null;
            }
            return pfad.substring(kontext.length());
        }

        private static boolean sicherImBereich(String pfad, String... bereiche) {
            return SICHERER_PFAD.matcher(pfad).matches()
                    && Arrays.stream(pfad.substring(1).split("/")).noneMatch(s -> ".".equals(s) || "..".equals(s))
                    && Arrays.stream(bereiche).anyMatch(bereich -> imBereich(pfad, bereich));
        }
    }

    /** Startseite nach der Anmeldung: ADMINISTRATOR {@code /admin}, alle anderen {@code /}. */
    public static String startseite(Collection<? extends GrantedAuthority> rechte) {
        return istAdmin(rechte) ? ADMIN_START : GAST_START;
    }

    private static boolean istAdmin(Collection<? extends GrantedAuthority> rechte) {
        return rechte.stream().anyMatch(a -> ADMIN_AUTHORITY.equals(a.getAuthority()));
    }

    /** {@code bereich} selbst oder ein Pfad darunter. */
    static boolean imBereich(String pfad, String bereich) {
        return pfad.equals(bereich) || pfad.startsWith(bereich + "/");
    }

    /**
     * Nach dem Login zur gespeicherten Zielseite (Vorrang); sonst zur gemerkten Formularseite einer
     * abgelaufenen Session ({@link AbgelaufenesFormular}), eine unter {@code /admin} nur fuer
     * ADMINISTRATOR; sonst ADMINISTRATOR nach {@code /admin}, alle anderen nach {@code /}. Die
     * gemerkte Formularseite wird in jedem Fall aus der Session entfernt.
     *
     * <p>Hat der Browser noch keine Sprache gewaehlt (kein Cookie), gilt ab jetzt die Profilsprache des
     * Kontos ({@link KontoBenutzer}).
     */
    static class ZielNachRolle extends SavedRequestAwareAuthenticationSuccessHandler {

        private final LocaleResolver sprachen;

        ZielNachRolle(LocaleResolver sprachen) {
            this.sprachen = sprachen;
            setDefaultTargetUrl(GAST_START);
        }

        @Override
        public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response,
                Authentication authentication) throws ServletException, IOException {
            HttpSession session = request.getSession(false);
            if (session != null) {
                Object formularseite = session.getAttribute(ZIEL_NACH_LOGIN);
                session.removeAttribute(ZIEL_NACH_LOGIN);
                if (formularseite instanceof String ziel) {
                    request.setAttribute(ZIEL_NACH_LOGIN, ziel);
                }
            }
            if (authentication.getPrincipal() instanceof KontoBenutzer konto
                    && !SprachKonfiguration.hatGewaehlt(request)) {
                sprachen.setLocale(request, response, konto.sprache().locale());
            }
            super.onAuthenticationSuccess(request, response, authentication);
        }

        @Override
        protected String determineTargetUrl(HttpServletRequest request, HttpServletResponse response,
                Authentication authentication) {
            boolean admin = istAdmin(authentication.getAuthorities());
            if (request.getAttribute(ZIEL_NACH_LOGIN) instanceof String ziel
                    && (admin || !imBereich(ziel, ADMIN_START))) {
                return ziel;
            }
            return admin ? ADMIN_START : super.determineTargetUrl(request, response, authentication);
        }
    }
}
