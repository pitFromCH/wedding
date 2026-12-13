package ch.janaclaudio.hochzeit.common;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Security-Header auf jeder Antwort, auch auf solchen, die vor Spring Security enden
 * (Vorschau-Gate) und auf Fehler- und Asset-Antworten: CSP, {@code nosniff},
 * {@code Referrer-Policy}. Spring Security setzt dieselben Werte; vorhandene Header
 * ueberschreibt es nicht. Bewusst kein HSTS (siehe {@code docs/betrieb.md}).
 */
public class SicherheitsHeaderFilter extends OncePerRequestFilter {

    static final String CSP = "default-src 'self'; img-src 'self' data:; object-src 'none'; base-uri 'self'; "
            + "form-action 'self'; frame-ancestors 'none'";
    static final String REFERRER_POLICY = "strict-origin-when-cross-origin";

    @Override
    protected boolean shouldNotFilterErrorDispatch() {
        return false;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        response.setHeader("Content-Security-Policy", CSP);
        response.setHeader("X-Content-Type-Options", "nosniff");
        response.setHeader("Referrer-Policy", REFERRER_POLICY);
        chain.doFilter(request, response);
    }
}
