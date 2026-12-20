package ch.janaclaudio.hochzeit.common;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpMethod;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.StandardServletMultipartResolver;
import org.springframework.web.servlet.FlashMap;
import org.springframework.web.servlet.support.SessionFlashMapManager;

/**
 * Zu grosse Uploads (ueber {@code spring.servlet.multipart.max-file-size} bzw.
 * {@code max-request-size}) fuehren fuer eingeloggte Benutzer per 302 zurueck auf dieselbe Adresse
 * (GET) mit dem Flash-Attribut {@value #FLASH_ZU_GROSS}; die Seite zeigt dann ihre Grenzen-Meldung.
 *
 * <p>Warum ein Filter: Der {@code CsrfFilter} liest das Token per {@code getParameter} und loest
 * damit das Multipart-Parsing in Tomcat aus. Scheitert es an der Groesse, antwortet Tomcat mit
 * seiner eigenen 413-Seite, bevor ein Controller oder {@code @ExceptionHandler} die
 * {@link MaxUploadSizeExceededException} sieht. Dieser Filter laeuft deshalb in der
 * Security-Kette vor dem {@code CsrfFilter} (nach dem Laden der Session) und parst den Upload
 * selbst. Ohne Login und bei anderen Multipart-Fehlern laeuft die Kette unveraendert weiter.
 */
public class UploadGrenzeFilter extends OncePerRequestFilter {

    /** Flash-Attribut ({@code Boolean.TRUE}) nach einem zu grossen Upload. */
    public static final String FLASH_ZU_GROSS = "uploadZuGross";

    private static final Logger LOG = LoggerFactory.getLogger(UploadGrenzeFilter.class);

    private final StandardServletMultipartResolver multipart = new StandardServletMultipartResolver();
    private final SessionFlashMapManager flashMaps = new SessionFlashMapManager();

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !HttpMethod.POST.matches(request.getMethod()) || !multipart.isMultipart(request);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (eingeloggt()) {
            try {
                multipart.resolveMultipart(request);
            } catch (MaxUploadSizeExceededException e) {
                LOG.info("Upload ueber der Multipart-Grenze abgelehnt");
                zurueck(request, response);
                return;
            } catch (RuntimeException e) {
                // Andere Multipart-Fehler behandelt die Kette wie bisher.
                LOG.debug("Multipart nicht lesbar", e);
            }
        }
        chain.doFilter(request, response);
    }

    private void zurueck(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String ziel = request.getRequestURI();
        FlashMap flash = new FlashMap();
        flash.put(FLASH_ZU_GROSS, Boolean.TRUE);
        flash.setTargetRequestPath(ziel);
        flashMaps.saveOutputFlashMap(flash, request, response);
        response.sendRedirect(response.encodeRedirectURL(ziel));
    }

    private static boolean eingeloggt() {
        Authentication anmeldung = SecurityContextHolder.getContext().getAuthentication();
        return anmeldung != null && anmeldung.isAuthenticated();
    }
}
