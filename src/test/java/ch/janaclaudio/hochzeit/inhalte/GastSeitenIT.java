package ch.janaclaudio.hochzeit.inhalte;

import static ch.janaclaudio.hochzeit.common.Browser.csrf;
import static ch.janaclaudio.hochzeit.common.Browser.ort;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ch.janaclaudio.hochzeit.common.Bereich;
import ch.janaclaudio.hochzeit.common.Browser;
import ch.janaclaudio.hochzeit.common.Rolle;
import ch.janaclaudio.hochzeit.common.Sprache;
import ch.janaclaudio.hochzeit.gaeste.service.GaesteVerwaltung;
import ch.janaclaudio.hochzeit.gaeste.service.GastDaten;
import ch.janaclaudio.hochzeit.inhalte.service.GastSeite;
import ch.janaclaudio.hochzeit.testbasis.MariaDbKontext;
import ch.janaclaudio.hochzeit.testbasis.Testdaten;
import java.net.URI;
import java.net.http.HttpResponse;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * Startseite mit Login ueber echtes HTTP unter {@code /produktion} (Stories 3.3, 4.1): Navigation und Sektionen nur
 * fuer eigene Bereiche, Direktaufruf eines Bereichs (302/403/404/Login), Gaesteansicht des Admins,
 * Texte auf Franzoesisch und die Pruefung direkt am Service.
 */
@SpringBootTest(
        webEnvironment = WebEnvironment.RANDOM_PORT,
        properties = {
                "server.servlet.context-path=/produktion",
                Testdaten.ADMIN_EMAIL_PROPERTY,
                Testdaten.ADMIN_PASSWORT_PROPERTY})
@Import(MariaDbKontext.class)
class GastSeitenIT {

    private static final String KONTEXT = "/produktion";
    private static final String EMAIL = "anna@x.ch";
    private static final String PASSWORT = "Sonnenblume-42";
    private static final String OHNE_BEREICH =
            "Für euch ist noch kein Bereich freigeschaltet. Meldet euch bei uns, wenn ihr das nicht erwartet.";
    private static final String ADMIN_HINWEIS = "Du siehst die Seite wie ein Gast mit allen Rollen.";
    private static final Pattern NAVIGATIONSPUNKT =
            Pattern.compile("class=\"gast-navigation__link\" href=\"#([^\"]+)\">([^<]+)</a>");
    private static final Pattern SEKTION = Pattern.compile("<section[^>]* id=\"([^\"]+)\"");

    @Value("${local.server.port}")
    private int port;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private GaesteVerwaltung gaeste;

    @Autowired
    private PasswordEncoder passwortEncoder;

    @Autowired
    private GastSeite gastSeite;

    private Browser browser;

    @BeforeEach
    void leer() {
        Testdaten.leereGaeste(jdbc);
        browser = Browser.http(port, KONTEXT);
    }

    // ------------------------------------------------------------ GET /

    @Test
    void teilRollenSehenNurIhreBereiche() throws Exception {
        gastAngemeldet(Rolle.APERO, Rolle.WUNSCHLISTE);

        HttpResponse<String> seite = browser.get("/");

        assertThat(seite.statusCode()).isEqualTo(200);
        assertThat(navigation(seite)).containsExactly("apero=Apéro", "wunschliste=Wünsche");
        assertThat(sektionen(seite)).containsExactly("apero", "wunschliste");
        assertThat(seite.body())
                .contains("id=\"apero-titel\">Apéro</h2>", "id=\"wunschliste-titel\">Wünsche</h2>")
                .contains(">Hier findet ihr bald mehr.</p>")
                .contains("<h1 class=\"gast-namen\"", "id=\"countdown\"", ">Schön, dass ihr da seid!</p>")
                .contains("class=\"gast-sprachen\"")
                .contains("href=\"/produktion/?lang=fr\"")
                .containsPattern("/produktion/js/gast-navigation-[0-9a-f]{32}\\.js")
                .containsPattern("(?s)<form class=\"gast-navigation__abmelden\" method=\"post\""
                        + " action=\"/produktion/logout\">(?:(?!</form>).)*"
                        + "<input type=\"hidden\" name=\"_csrf\" value=\"[^\"]+\"")
                .doesNotContain("\"hochzeit", "#hochzeit", ">Hochzeit<", "\"ferien", "#ferien", "Ferien")
                .doesNotContain("gast-kopf", OHNE_BEREICH, ADMIN_HINWEIS, "/produktion/admin", "??")
                .doesNotContain("/produktion/login", "Meldet euch an");

        // Hamburger-Knopf und Menue gehoeren zusammen.
        Matcher menue = Pattern.compile("<div class=\"gast-navigation__menue[^\"]*\" id=\"([^\"]+)\"")
                .matcher(seite.body());
        assertThat(menue.find()).as("Menue mit id").isTrue();
        Matcher knopf = Pattern.compile("<button class=\"gast-navigation__knopf[^>]*>").matcher(seite.body());
        assertThat(knopf.find()).as("Hamburger-Knopf").isTrue();
        assertThat(knopf.group())
                .contains("data-bs-toggle=\"collapse\"")
                .contains("data-bs-target=\"#" + menue.group(1) + "\"")
                .contains("aria-controls=\"" + menue.group(1) + "\"");
    }

    @Test
    void ohneRolleKopfteilUndHinweis() throws Exception {
        gastAngemeldet();

        HttpResponse<String> seite = browser.get("/");

        assertThat(seite.statusCode()).isEqualTo(200);
        assertThat(navigation(seite)).isEmpty();
        assertThat(sektionen(seite)).isEmpty();
        assertThat(seite.body())
                .contains("<h1 class=\"gast-namen\"", "id=\"countdown\"", OHNE_BEREICH, "gast-navigation__abmelden")
                .doesNotContain("gast-navigation__liste", "Hier findet ihr bald mehr.", "/produktion/login", "??");
        for (Bereich bereich : Bereich.values()) {
            assertThat(seite.body()).doesNotContain("\"" + bereich.pfad(), "#" + bereich.pfad());
        }
    }

    @Test
    void gewaehlteSpracheFranzoesisch() throws Exception {
        gastAngemeldet(Rolle.HOCHZEIT);
        HttpResponse<String> seite = browser.get("/?lang=fr");
        assertThat(navigation(seite)).containsExactly("hochzeit=Mariage");
        assertThat(seite.body())
                .contains("<html lang=\"fr-CH\"", ">Nous sommes ravis que vous soyez là !</p>", "id=\"hochzeit-titel\">Mariage</h2>")
                .contains(">Vous en saurez bientôt plus ici.</p>", ">Se déconnecter</button>")
                .contains("aria-label=\"Menu\"", "aria-label=\"Rubriques\"")
                .doesNotContain("??");
        assertThat(browser.get("/gast/ferien").body())
                .contains(">Accès refusé</h1>", ">Vers la page d’accueil</a>");

        jdbc.update("DELETE FROM konto_rolle WHERE konto_id IN (SELECT id FROM konto WHERE email = ?)", EMAIL);
        browser = Browser.http(port, KONTEXT);
        anmelden(EMAIL, PASSWORT);
        assertThat(browser.get("/?lang=fr").body())
                .contains("Aucune rubrique n’est encore accessible pour vous. Contactez-nous si cela vous surprend.");
    }

    @Test
    void abgelaufeneSessionZeigtSeiteOhneLogin() throws Exception {
        gastAngemeldet(Rolle.APERO);
        browser.setzeCookie("JSESSIONID", "abgelaufen");

        HttpResponse<String> seite = browser.get("/");

        assertThat(seite.statusCode()).isEqualTo(200);
        assertThat(sektionen(seite)).isEmpty();
        assertThat(seite.body()).contains("href=\"/produktion/login\">Anmelden</a>")
                .doesNotContain("gast-navigation", "/produktion/logout");
    }

    // ------------------------------------------- GET /gast und /gast/{bereich}

    @Test
    void alteAdresseFuehrtAufDieStartseite() throws Exception {
        HttpResponse<String> anonym = browser.get("/gast");
        assertThat(anonym.statusCode()).isEqualTo(302);
        assertThat(ort(anonym)).endsWith(KONTEXT + "/login");

        browser = Browser.http(port, KONTEXT);
        gastAngemeldet(Rolle.APERO);
        HttpResponse<String> antwort = browser.get("/gast");
        assertThat(antwort.statusCode()).isEqualTo(302);
        assertThat(ort(antwort)).isEqualTo(KONTEXT + "/");
    }

    @Test
    void direktaufrufMitRolleSpringtZurSektion() throws Exception {
        gastAngemeldet(Rolle.HOCHZEIT);
        HttpResponse<String> antwort = browser.get("/gast/hochzeit");
        assertThat(antwort.statusCode()).isEqualTo(302);
        assertThat(ort(antwort)).isEqualTo(KONTEXT + "/#hochzeit");
    }

    @Test
    void direktaufrufOhneRolleGibt403() throws Exception {
        gastAngemeldet(Rolle.APERO);
        HttpResponse<String> antwort = browser.get("/gast/hochzeit");
        assertThat(antwort.statusCode()).isEqualTo(403);
        assertThat(antwort.body())
                .contains("<title>Kein Zugriff · Jana &amp; Claudio</title>", ">Kein Zugriff</h1>")
                .contains("<a class=\"gast-knopf\" href=\"/produktion/\">Zur Homepage</a>")
                .contains("class=\"gast-kopf\"", "class=\"gast-sprachen\"")
                .doesNotContain("og:", "??");
    }

    @Test
    void unbekannterBereichGibt404() throws Exception {
        gastAngemeldet(Rolle.APERO);
        HttpResponse<String> antwort = browser.get("/gast/irgendwas");
        assertThat(antwort.statusCode()).isEqualTo(404);
        assertThat(antwort.body())
                .contains("<a class=\"gast-knopf\" href=\"/produktion/\">Zur Homepage</a>");
        assertThat(browser.get("/gast/APERO").statusCode()).isEqualTo(404);
    }

    @Test
    void anonymZumLoginUndDanachZumBereich() throws Exception {
        gast(Rolle.HOCHZEIT);
        HttpResponse<String> anonym = browser.get("/gast/hochzeit");
        assertThat(anonym.statusCode()).isEqualTo(302);
        assertThat(ort(anonym)).endsWith(KONTEXT + "/login");

        URI ziel = URI.create(ort(anmelden(EMAIL, PASSWORT)));
        assertThat(ziel.getPath()).isEqualTo(KONTEXT + "/gast/hochzeit");
        String query = ziel.getQuery() == null ? "" : "?" + ziel.getQuery();
        assertThat(ort(browser.get("/gast/hochzeit" + query))).isEqualTo(KONTEXT + "/#hochzeit");
    }

    @Test
    void anonym403FuehrtZurHomepage() throws Exception {
        HttpResponse<String> antwort = browser.post("/datenschutz", Map.of());
        assertThat(antwort.statusCode()).isEqualTo(403);
        assertThat(antwort.body())
                .contains(">Kein Zugriff</h1>")
                .contains("<a class=\"gast-knopf\" href=\"/produktion/\">Zur Homepage</a>");
    }

    // ------------------------------------------------------------- Admin

    @Test
    void adminSiehtAlleBereicheUndKommtZurueck() throws Exception {
        anmelden(Testdaten.ADMIN_EMAIL, Testdaten.ADMIN_PASSWORT);
        assertThat(browser.get("/admin").body())
                .containsPattern("href=\"/produktion/\">\\s*<span class=\"nav-link-title\">Gästeansicht</span>")
                .contains("href=\"/produktion/\">Zur Gästeansicht</a>");

        List<String> alle = Arrays.stream(Bereich.values()).map(Bereich::pfad).toList();
        for (Sprache sprache : Sprache.values()) {
            HttpResponse<String> seite = browser.get("/?lang=" + sprache.code());
            assertThat(seite.statusCode()).isEqualTo(200);
            assertThat(sektionen(seite)).as(sprache.code()).isEqualTo(alle);
            assertThat(navigation(seite)).as(sprache.code()).hasSameSizeAs(alle);
            assertThat(seite.body()).as(sprache.code())
                    .contains("href=\"/produktion/admin\" lang=\"de-CH\">Admin</a>", ADMIN_HINWEIS)
                    .doesNotContain("??");
        }
        assertThat(ort(browser.get("/gast/ferien"))).isEqualTo(KONTEXT + "/#ferien");
    }

    // ------------------------------------------------------------ Service

    @Test
    void servicePrueftSelbst() {
        assertThat(als("ROLE_HOCHZEIT", () -> gastSeite.anker(Bereich.HOCHZEIT))).isEqualTo("hochzeit");
        assertThat(als("ROLE_ADMINISTRATOR", () -> gastSeite.anker(Bereich.HOCHZEIT))).isEqualTo("hochzeit");
        assertThatThrownBy(() -> als("ROLE_APERO", () -> gastSeite.anker(Bereich.HOCHZEIT)))
                .isInstanceOf(AccessDeniedException.class);
    }

    // ------------------------------------------------------------- Hilfen

    /** Navigationspunkte als {@code anker=Text}. */
    private static List<String> navigation(HttpResponse<String> seite) {
        return NAVIGATIONSPUNKT.matcher(seite.body()).results().map(t -> t.group(1) + "=" + t.group(2)).toList();
    }

    private static List<String> sektionen(HttpResponse<String> seite) {
        return SEKTION.matcher(seite.body()).results().map(t -> t.group(1)).toList();
    }

    private void gastAngemeldet(Rolle... rollen) throws Exception {
        gast(rollen);
        assertThat(ort(anmelden(EMAIL, PASSWORT))).isEqualTo(KONTEXT + "/");
    }

    /** Gast mit Passwort; ohne Rolle wird die (beim Erfassen noetige) Rolle danach entfernt. */
    private void gast(Rolle... rollen) {
        Set<Rolle> erfasst = rollen.length == 0 ? Set.of(Rolle.APERO) : Set.of(rollen);
        als("ROLE_ADMINISTRATOR",
                () -> gaeste.erfassen(new GastDaten("Muster", "Anna", EMAIL, erfasst, Sprache.DE)));
        jdbc.update("UPDATE konto SET passwort_hash = ? WHERE email = ?", passwortEncoder.encode(PASSWORT), EMAIL);
        if (rollen.length == 0) {
            jdbc.update("DELETE FROM konto_rolle WHERE konto_id IN (SELECT id FROM konto WHERE email = ?)", EMAIL);
        }
    }

    private HttpResponse<String> anmelden(String email, String passwort) throws Exception {
        HttpResponse<String> login = browser.post("/login", Map.of(
                "email", email, "passwort", passwort, "_csrf", csrf(browser.get("/login"))));
        assertThat(login.statusCode()).isEqualTo(302);
        assertThat(ort(login)).doesNotContain("fehler");
        return login;
    }

    private static <T> T als(String authority, Supplier<T> aktion) {
        SecurityContextHolder.getContext().setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                "test@example.ch", null, AuthorityUtils.createAuthorityList(authority)));
        try {
            return aktion.get();
        } finally {
            SecurityContextHolder.clearContext();
        }
    }
}
