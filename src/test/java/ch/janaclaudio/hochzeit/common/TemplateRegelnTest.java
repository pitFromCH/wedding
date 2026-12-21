package ch.janaclaudio.hochzeit.common;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Theming- und CSP-Regeln fuer Templates und Komponenten-CSS (Story 1.3): Farben, Schriften
 * und Stile nur ueber die Theme-Dateien, kein Inline-Script und keine Inline-Handler.
 */
class TemplateRegelnTest {

    static final List<Path> TEMPLATE_ORDNER =
            List.of(Path.of("src/main/resources/templates"), Path.of("src/test/resources/templates"));
    static final Path CSS_ORDNER = Path.of("src/main/resources/static/css");

    /** Hex-Farbwert ({@code #abc}, {@code #c48a5a}, {@code #c48a5aff}), nicht HTML-Entity oder Anker. */
    private static final Pattern HEX_FARBE =
            Pattern.compile("(?<![&\\w])#(?:[0-9a-fA-F]{8}|[0-9a-fA-F]{6}|[0-9a-fA-F]{3,4})(?![\\w-])");
    private static final Pattern STYLE_ATTRIBUT = Pattern.compile("(?i)[\\s:]style\\s*=");
    private static final Pattern STYLE_ELEMENT = Pattern.compile("(?i)<style[\\s>]");
    private static final Pattern SCHRIFT = Pattern.compile("(?i)font-family|\\b(Cormorant Garamond|Great Vibes|Jost)\\b");
    private static final Pattern SCRIPT_OHNE_SRC = Pattern.compile("(?i)<script(?![^>]*[\\s:]src\\s*=)[^>]*>");
    private static final Pattern INLINE_HANDLER = Pattern.compile("(?i)[\\s:]on[a-z]+\\s*=");
    /** Fester absoluter Pfad statt {@code @{...}} (kennt den Kontextpfad nicht). */
    private static final Pattern ABSOLUTER_PFAD = Pattern.compile("(?i)(?<![\\w:-])(href|src|action)\\s*=\\s*[\"']/");
    private static final Pattern HOST = Pattern.compile("(?i)https?://");
    static final Path JAVA_ORDNER = Path.of("src/main/java");

    /** Regelverstoesse eines Templates, leer wenn alles stimmt. */
    static List<String> pruefeTemplate(String html) {
        List<String> verstoesse = new ArrayList<>();
        melde(verstoesse, HEX_FARBE, html, "Hex-Farbwert");
        melde(verstoesse, STYLE_ATTRIBUT, html, "style-Attribut");
        melde(verstoesse, STYLE_ELEMENT, html, "style-Element");
        melde(verstoesse, SCHRIFT, html, "Schriftname");
        melde(verstoesse, SCRIPT_OHNE_SRC, html, "Inline-Script");
        melde(verstoesse, INLINE_HANDLER, html, "Inline-Handler");
        melde(verstoesse, ABSOLUTER_PFAD, html, "absoluter Pfad");
        melde(verstoesse, HOST, html, "Host");
        return verstoesse;
    }

    /** Mail-Vorlagen unter {@code templates/mail/}. */
    static final Path MAIL_ORDNER = Path.of("src/main/resources/templates/mail");

    /**
     * Regelverstoesse einer Mail-Vorlage (Story 3.1). Mail-Programme kennen weder die Theme-Dateien
     * noch externes CSS; Farben, Schrift und Stile stehen deshalb inline. Es gelten weiter: kein
     * Script, keine Handler, kein absoluter Pfad und kein Host (also keine externen Bilder; das
     * Kopfbild ist per {@code cid:} eingebettet).
     */
    static List<String> pruefeMailTemplate(String html) {
        List<String> verstoesse = new ArrayList<>();
        melde(verstoesse, SCRIPT_OHNE_SRC, html, "Inline-Script");
        melde(verstoesse, Pattern.compile("(?i)<script"), html, "Script");
        melde(verstoesse, INLINE_HANDLER, html, "Inline-Handler");
        melde(verstoesse, ABSOLUTER_PFAD, html, "absoluter Pfad");
        melde(verstoesse, HOST, html, "Host");
        return verstoesse;
    }

    /** Regelverstoesse einer Komponenten-CSS-Datei (ausserhalb der Theme-Dateien). */
    static List<String> pruefeKomponentenCss(String css) {
        List<String> verstoesse = new ArrayList<>();
        melde(verstoesse, HEX_FARBE, css, "Hex-Farbwert");
        return verstoesse;
    }

    private static void melde(List<String> verstoesse, Pattern regel, String text, String name) {
        regel.matcher(text).results().forEach(t -> verstoesse.add(name + ": " + t.group().strip()));
    }

    @Test
    void templatesHaltenDieRegelnEin() {
        List<Path> templates = TEMPLATE_ORDNER.stream().flatMap(o -> dateien(o, ".html")).toList();
        assertThat(templates).hasSizeGreaterThanOrEqualTo(11);
        for (Path template : templates) {
            boolean mail = template.startsWith(MAIL_ORDNER);
            assertThat(mail ? pruefeMailTemplate(lies(template)) : pruefeTemplate(lies(template)))
                    .as(template.toString()).isEmpty();
        }
    }

    @Test
    void mailVorlagenSindVorhanden() {
        assertThat(dateien(MAIL_ORDNER, ".html")).isNotEmpty();
    }

    @Test
    void komponentenCssOhneFarbwerte() {
        List<Path> css = dateien(CSS_ORDNER, ".css")
                .filter(d -> !d.getFileName().toString().startsWith("theme-"))
                .toList();
        assertThat(css).extracting(d -> d.getFileName().toString()).contains("guest.css", "admin.css");
        for (Path datei : css) {
            assertThat(pruefeKomponentenCss(lies(datei))).as(datei.toString()).isEmpty();
        }
    }

    /** Kein Host und kein Schema im Produktivcode: Adressen entstehen kontextrelativ zur Laufzeit. */
    @Test
    void javaQuellenOhneHost() {
        List<Path> quellen = dateien(JAVA_ORDNER, ".java").toList();
        assertThat(quellen).hasSizeGreaterThanOrEqualTo(20);
        for (Path quelle : quellen) {
            assertThat(HOST.matcher(lies(quelle)).find()).as(quelle.toString()).isFalse();
        }
    }

    @Test
    void themeDateienTragenDieFarben() {
        assertThat(lies(CSS_ORDNER.resolve("theme-guest.css"))).contains("--guest-primary: #6f5634;");
        assertThat(lies(CSS_ORDNER.resolve("theme-admin.css"))).contains("--admin-primary: #8c5730;");
    }

    @Nested
    class RegelnErkennenVerstoesse {

        @Test
        void hexFarbe() {
            assertThat(pruefeTemplate("<p class=\"x\">#c48a5a</p>")).containsExactly("Hex-Farbwert: #c48a5a");
            assertThat(pruefeTemplate("<p th:text=\"#{a.b}\">&#160;<a href=\"#inhalt\">x</a></p>")).isEmpty();
            assertThat(pruefeKomponentenCss(".a { color: #fff; }")).hasSize(1);
            assertThat(pruefeKomponentenCss(".a { color: var(--guest-text); }")).isEmpty();
        }

        @Test
        void styleAttributUndElement() {
            assertThat(pruefeTemplate("<p style=\"color: red\">x</p>")).hasSize(1);
            assertThat(pruefeTemplate("<p th:style=\"${s}\">x</p>")).hasSize(1);
            assertThat(pruefeTemplate("<style>p{}</style>")).hasSize(1);
        }

        @Test
        void schriftname() {
            assertThat(pruefeTemplate("<p class=\"x\">Great Vibes</p>")).hasSize(1);
            assertThat(pruefeTemplate("<p class=\"x\">Cormorant Garamond</p>")).hasSize(1);
            assertThat(pruefeTemplate("<p class=\"x\">Jost</p>")).hasSize(1);
        }

        @Test
        void inlineScriptUndHandler() {
            assertThat(pruefeTemplate("<script>alert(1)</script>")).containsExactly("Inline-Script: <script>");
            assertThat(pruefeTemplate("<script th:src=\"@{/a.js}\" defer></script>")).isEmpty();
            assertThat(pruefeTemplate("<a onclick=\"x()\">x</a>")).hasSize(1);
            assertThat(pruefeTemplate("<a th:onclick=\"x()\">x</a>")).hasSize(1);
        }

        @Test
        void absoluterPfadUndHost() {
            assertThat(pruefeTemplate("<a href=\"/admin\">x</a>")).containsExactly("absoluter Pfad: href=\"/");
            assertThat(pruefeTemplate("<form action='/login'></form>")).hasSize(1);
            assertThat(pruefeTemplate("<img src=\"/img/a.jpg\">")).hasSize(1);
            assertThat(pruefeTemplate("<a href=\"https://example.ch\">x</a>")).containsExactly("Host: https://");
            assertThat(pruefeTemplate("<p>http://example.ch</p>")).hasSize(1);
            assertThat(pruefeTemplate("<a th:href=\"@{/admin}\" href=\"#inhalt\">x</a>")).isEmpty();
            assertThat(pruefeTemplate("<form th:action=\"@{/login}\"></form>")).isEmpty();
        }

        @Test
        void mailVorlageErlaubtStileAberKeineExternenBilder() {
            assertThat(pruefeMailTemplate("<p style=\"color:#2b2622;font-family:'Cormorant Garamond',Georgia\">x</p>"))
                    .isEmpty();
            assertThat(pruefeMailTemplate("<img src=\"cid:kopfbild\" alt=\"\">")).isEmpty();
            assertThat(pruefeMailTemplate("<img src=\"https://example.ch/a.jpg\">")).containsExactly("Host: https://");
            assertThat(pruefeMailTemplate("<img src=\"/img/a.jpg\">")).hasSize(1);
            assertThat(pruefeMailTemplate("<script th:src=\"@{/a.js}\"></script>")).containsExactly("Script: <script");
        }
    }

    static Stream<Path> dateien(Path ordner, String endung) {
        try (Stream<Path> alle = Files.walk(ordner)) {
            return alle.filter(Files::isRegularFile)
                    .filter(d -> d.getFileName().toString().endsWith(endung))
                    .sorted()
                    .toList()
                    .stream();
        } catch (IOException e) {
            throw new UncheckedIOException(ordner.toString(), e);
        }
    }

    static String lies(Path datei) {
        try {
            return Files.readString(datei, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(datei.toString(), e);
        }
    }
}
