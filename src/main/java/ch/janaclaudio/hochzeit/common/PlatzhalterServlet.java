package ch.janaclaudio.hochzeit.common;

import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.URL;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Liefert den unveraenderten Platzhalter aus {@code classpath:platzhalter/} (Story 1.6), wie
 * bisher nginx ({@code platzhalter/nginx.conf}): existiert der Pfad als Datei, diese Datei, sonst
 * {@code index.html} ({@code try_files $uri /index.html}). Nur GET und HEAD, alles andere 405
 * ohne Body. Header: {@code X-Content-Type-Options}, {@code Referrer-Policy}, {@code index.html}
 * {@code no-cache}, Bilder 7 Tage. Bewusst keine CSP (Inline-Code, Google Fonts).
 *
 * <p>Reines Servlet ohne Spring und ohne Session; laeuft in einem eigenen Tomcat-Kontext
 * ({@link PlatzhalterKonfiguration}).
 */
public class PlatzhalterServlet extends HttpServlet {

    static final String ORDNER = "platzhalter";
    static final String INDEX = "/index.html";
    static final String BILDER = "/img/";
    static final String CACHE_INDEX = "no-cache";
    static final String CACHE_BILDER = "max-age=604800";

    private static final long serialVersionUID = 1L;

    /** Erlaubte Pfadsegmente: keine Punkte am Anfang (also kein {@code .} und {@code ..}). */
    private static final Pattern SEGMENT = Pattern.compile("[A-Za-z0-9_-][A-Za-z0-9._-]*");

    private static final Map<String, String> TYPEN = Map.of(
            "html", "text/html;charset=UTF-8",
            "jpg", "image/jpeg",
            "jpeg", "image/jpeg",
            "png", "image/png",
            "webp", "image/webp",
            "svg", "image/svg+xml",
            "ico", "image/x-icon");

    private final transient ClassLoader quelle;

    public PlatzhalterServlet() {
        this(PlatzhalterServlet.class.getClassLoader());
    }

    PlatzhalterServlet(ClassLoader quelle) {
        this.quelle = quelle;
    }

    @Override
    protected void service(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String methode = request.getMethod();
        boolean head = "HEAD".equals(methode);
        if (!head && !"GET".equals(methode)) {
            response.setStatus(HttpServletResponse.SC_METHOD_NOT_ALLOWED);
            response.setHeader("Allow", "GET, HEAD");
            sicherheitsHeader(response);
            response.setContentLength(0);
            // Antwort festschreiben, damit Tomcats Fehlerseite (mit Server-Info) nicht greift.
            response.flushBuffer();
            return;
        }
        Datei datei = finde(pfad(request));
        sicherheitsHeader(response);
        response.setStatus(HttpServletResponse.SC_OK);
        response.setContentType(datei.typ());
        response.setHeader("Cache-Control", datei.cache());
        response.setContentLength(datei.inhalt().length);
        if (!head) {
            response.getOutputStream().write(datei.inhalt());
        }
        response.flushBuffer();
    }

    private static void sicherheitsHeader(HttpServletResponse response) {
        response.setHeader("X-Content-Type-Options", "nosniff");
        response.setHeader("Referrer-Policy", "strict-origin-when-cross-origin");
    }

    private static String pfad(HttpServletRequest request) {
        String servletPfad = request.getServletPath();
        String info = request.getPathInfo();
        return (servletPfad == null ? "" : servletPfad) + (info == null ? "" : info);
    }

    /** Datei zum Pfad oder {@code index.html}. */
    Datei finde(String pfad) {
        String normal = normalisiert(pfad);
        if (normal != null) {
            Datei datei = lade(normal);
            if (datei != null) {
                return datei;
            }
        }
        Datei index = lade(INDEX);
        if (index == null) {
            throw new IllegalStateException("classpath:" + ORDNER + INDEX + " fehlt");
        }
        return index;
    }

    /**
     * Pfad nur aus erlaubten Segmenten mit bekannter Endung, sonst {@code null} (dann
     * {@code index.html}). Verhindert {@code ..}, leere Segmente, Backslashes und Verzeichnisse.
     */
    static String normalisiert(String pfad) {
        if (pfad == null || pfad.length() < 2 || pfad.charAt(0) != '/') {
            return null;
        }
        String[] segmente = pfad.substring(1).split("/", -1);
        for (String segment : segmente) {
            if (!SEGMENT.matcher(segment).matches()) {
                return null;
            }
        }
        return typ(pfad) == null ? null : pfad;
    }

    private static String typ(String pfad) {
        int punkt = pfad.lastIndexOf('.');
        if (punkt < 0 || punkt < pfad.lastIndexOf('/')) {
            return null;
        }
        return TYPEN.get(pfad.substring(punkt + 1).toLowerCase(Locale.ROOT));
    }

    private Datei lade(String pfad) {
        URL url = quelle.getResource(ORDNER + pfad);
        if (url == null) {
            return null;
        }
        try (InputStream ein = url.openStream()) {
            String cache = pfad.startsWith(BILDER) ? CACHE_BILDER : CACHE_INDEX;
            return new Datei(ein.readAllBytes(), typ(pfad), cache);
        } catch (IOException e) {
            throw new UncheckedIOException("Platzhalter-Datei nicht lesbar: " + pfad, e);
        }
    }

    /** Inhalt, {@code Content-Type} und {@code Cache-Control} einer Datei. */
    record Datei(byte[] inhalt, String typ, String cache) {
    }
}
