package ch.janaclaudio.hochzeit.common;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Vorschau-Gate vor Spring Security: ohne gueltiges Cookie {@value VorschauCookie#NAME} geht
 * jede Anfrage per 302 auf {@code /vorschau?ziel=...}. Ausgenommen sind die Vorschau-Seite
 * selbst, statische Assets und {@code /error}; Health laeuft auf dem Management-Port und sieht
 * diesen Filter nicht. Ein ungueltiges Cookie wird geloescht.
 */
public class VorschauFilter extends OncePerRequestFilter {

    static final String PFAD = "/vorschau";
    static final String ZIEL_PARAMETER = "ziel";

    private static final List<String> AUSNAHMEN_PRAEFIX = List.of("/css/", "/js/", "/img/", "/vendor/");
    private static final List<String> AUSNAHMEN_GENAU = List.of(PFAD, "/error");

    private final VorschauCookie cookie;
    private final Clock uhr;
    private final String cookiePfad;

    VorschauFilter(VorschauCookie cookie, Clock uhr, String cookiePfad) {
        this.cookie = cookie;
        this.uhr = uhr;
        this.cookiePfad = cookiePfad;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return ausgenommen(pfadInApp(request));
    }

    static boolean ausgenommen(String pfad) {
        return AUSNAHMEN_GENAU.contains(pfad) || AUSNAHMEN_PRAEFIX.stream().anyMatch(pfad::startsWith);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String wert = cookieWert(request);
        if (cookie.gueltig(wert, uhr.instant())) {
            chain.doFilter(request, response);
            return;
        }
        if (wert != null) {
            response.addHeader(HttpHeaders.SET_COOKIE, loeschCookie(cookiePfad).toString());
        }
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
        response.sendRedirect(request.getContextPath() + PFAD + zielParameter(request));
    }

    /** {@code ?ziel=<Pfad mit Query>} nur fuer GET/HEAD, sonst leer (Rueckkehr auf die Startseite). */
    private static String zielParameter(HttpServletRequest request) {
        String methode = request.getMethod();
        if (!"GET".equals(methode) && !"HEAD".equals(methode)) {
            return "";
        }
        String pfad = request.getRequestURI().substring(request.getContextPath().length());
        String query = request.getQueryString();
        String ziel = query == null ? pfad : pfad + "?" + query;
        if (ziel.isEmpty() || "/".equals(ziel)) {
            return "";
        }
        return "?" + ZIEL_PARAMETER + "=" + URLEncoder.encode(ziel, StandardCharsets.UTF_8);
    }

    static String cookieWert(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return null;
        }
        for (Cookie c : cookies) {
            if (VorschauCookie.NAME.equals(c.getName())) {
                return c.getValue();
            }
        }
        return null;
    }

    /** Pfad innerhalb der App, dekodiert und normalisiert (ohne Kontextpfad). */
    static String pfadInApp(HttpServletRequest request) {
        String pfad = request.getServletPath();
        String info = request.getPathInfo();
        pfad = info == null ? pfad : pfad + info;
        return pfad.isEmpty() ? "/" : pfad;
    }

    /** Gesetztes Cookie: {@code HttpOnly}, {@code Secure}, {@code SameSite=Lax}, Pfad = Kontextpfad, 30 Tage. */
    static ResponseCookie setzCookie(String wert, String pfad) {
        return basis(wert, pfad).maxAge(VorschauCookie.DAUER).build();
    }

    static ResponseCookie loeschCookie(String pfad) {
        return basis("", pfad).maxAge(Duration.ZERO).build();
    }

    private static ResponseCookie.ResponseCookieBuilder basis(String wert, String pfad) {
        return ResponseCookie.from(VorschauCookie.NAME, wert)
                .httpOnly(true)
                .secure(true)
                .sameSite("Lax")
                .path(pfad);
    }
}
