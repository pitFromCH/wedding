package ch.janaclaudio.hochzeit.zugang;

import static ch.janaclaudio.hochzeit.common.Browser.csrf;
import static ch.janaclaudio.hochzeit.common.Browser.ort;
import static ch.janaclaudio.hochzeit.zugang.LinkEinloesungIT.sha256;
import static ch.janaclaudio.hochzeit.zugang.LinkEinloesungIT.utc;
import static org.assertj.core.api.Assertions.assertThat;

import ch.janaclaudio.hochzeit.common.Browser;
import ch.janaclaudio.hochzeit.common.Rolle;
import ch.janaclaudio.hochzeit.common.Sprache;
import ch.janaclaudio.hochzeit.gaeste.service.GaesteVerwaltung;
import ch.janaclaudio.hochzeit.gaeste.service.GastDaten;
import ch.janaclaudio.hochzeit.testbasis.MariaDbKontext;
import ch.janaclaudio.hochzeit.testbasis.Testdaten;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * „Passwort setzen“ ueber echtes HTTP unter {@code /produktion} (Story 3.2): Seite in der
 * Profilsprache, Setzen mit Anmeldung und neuer Session-ID, Startseite, Fehler am Feld, 410 fuer
 * ungueltige und 403 fuer gesperrte Konten, doppelter POST, abgelaufene Session, spaeterer Login
 * und Sperren beendet die neue Session. Links mit bekanntem Token werden per JDBC angelegt.
 */
@SpringBootTest(
        webEnvironment = WebEnvironment.RANDOM_PORT,
        properties = {
                "server.servlet.context-path=/produktion",
                Testdaten.ADMIN_EMAIL_PROPERTY,
                Testdaten.ADMIN_PASSWORT_PROPERTY})
@Import(MariaDbKontext.class)
@ExtendWith(OutputCaptureExtension.class)
class LinkSeitenIT {

    private static final String KONTEXT = "/produktion";
    private static final String TOKEN = "Seiten-Token_0123456789abcdefghijklmnopqrstu";
    private static final String PASSWORT = "Sonnenblume-42";
    private static final String UNGUELTIG =
            "Dieser Link ist nicht mehr gültig. Meldet euch bei uns – wir schicken euch gerne einen neuen.";
    private static final String GESPERRT = "Euer Konto ist gesperrt. Bitte meldet euch bei uns.";

    @Value("${local.server.port}")
    private int port;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private GaesteVerwaltung gaeste;

    @Autowired
    private PasswordEncoder passwortEncoder;

    private Browser gast;

    @BeforeEach
    void leer() {
        Testdaten.leereGaeste(jdbc);
        gast = Browser.http(port, KONTEXT);
    }

    // ------------------------------------------------------------ Seite

    @Test
    void seiteErscheintInDerProfilsprache() throws Exception {
        Gast claire = gast("claire@example.fr", Sprache.FR);
        link(claire.konto(), TOKEN, Duration.ofDays(14));

        HttpResponse<String> seite = gast.get("/link/" + TOKEN);

        assertThat(seite.statusCode()).isEqualTo(200);
        assertThat(seite.body())
                .contains("<html lang=\"fr-CH\"")
                .contains("<title>Choisir un mot de passe · Jana &amp; Claudio</title>")
                .contains("gast-login")
                .contains("action=\"/produktion/link/" + TOKEN + "\"")
                .contains("type=\"password\" id=\"passwort\" name=\"passwort\"")
                .contains("type=\"password\" id=\"wiederholung\" name=\"wiederholung\"")
                .contains("id=\"passwort-hinweis\" class=\"gast-formular__hinweis\">Au moins 10 caractères.</p>")
                .contains("aria-describedby=\"passwort-hinweis\"")
                .contains("name=\"anzeigesprache\" value=\"fr\"")
                .containsPattern("aria-pressed=\"true\"\\s+lang=\"fr-CH\"")
                .doesNotContain("aria-invalid", "autofocus", "??");
        assertThat(csrf(seite)).isNotBlank();
        assertThat(Browser.gesetzteCookies(seite, "sprache")).as("Profilsprache setzt kein Cookie").isEmpty();

        // Gewaehlte Sprache hat Vorrang vor der Profilsprache.
        HttpResponse<String> englisch = gast.get("/link/" + TOKEN + "?lang=en");
        assertThat(englisch.body())
                .contains("<html lang=\"en\"")
                .contains("Set your password")
                .contains("At least 10 characters.")
                .contains("name=\"anzeigesprache\" value=\"en\"");
    }

    @Test
    void ungueltigerLinkGibt410() throws Exception {
        Gast anna = gast("anna@x.ch", Sprache.DE);
        link(anna.konto(), "abgelaufen", Duration.ofMinutes(-1));

        for (String pfad : new String[] {"/link/abgelaufen", "/link/unbekannt"}) {
            HttpResponse<String> antwort = gast.get(pfad);
            assertThat(antwort.statusCode()).as(pfad).isEqualTo(410);
            assertThat(antwort.body())
                    .contains("<body class=\"gast\">")
                    .contains("<title>Link nicht mehr gültig · Jana &amp; Claudio</title>")
                    .contains(UNGUELTIG)
                    .contains("href=\"/produktion/\"")
                    .contains(">Zur Homepage</a>")
                    .contains("<a href=\"/produktion/login\">Anmelden</a>")
                    .contains("<a href=\"/produktion/passwort-vergessen\">Neuen Link selbst anfordern</a>")
                    .contains("class=\"gast-sprachen\"")
                    .doesNotContain("name=\"passwort\"", "??");
        }
        assertThat(gast.get("/link/unbekannt?lang=it").body())
                .contains("Questo link non è più valido.")
                .contains(">Richiedere un nuovo link</a>");
        HttpResponse<String> post = gast.post("/link/unbekannt", Map.of(
                "passwort", PASSWORT, "wiederholung", PASSWORT, "_csrf", csrf(gast.get("/login"))));
        assertThat(post.statusCode()).isEqualTo(410);
    }

    @Test
    void gesperrtesKontoGibt403UndSetztKeinPasswort() throws Exception {
        Gast anna = gast("anna@x.ch", Sprache.DE);
        link(anna.konto(), TOKEN, Duration.ofDays(14));
        alsAdmin(() -> gaeste.sperren(anna.haushalt()));

        HttpResponse<String> seite = gast.get("/link/" + TOKEN);
        assertThat(seite.statusCode()).isEqualTo(403);
        assertThat(seite.body())
                .contains(GESPERRT)
                .contains(">Zur Homepage</a>")
                .contains("class=\"gast-sprachen\"")
                .doesNotContain("name=\"passwort\"");

        HttpResponse<String> post = gast.post("/link/" + TOKEN, Map.of(
                "passwort", PASSWORT, "wiederholung", PASSWORT, "_csrf", csrf(gast.get("/login"))));
        assertThat(post.statusCode()).isEqualTo(403);
        assertThat(post.body()).contains(GESPERRT);
        assertThat(passwortHash(anna.konto())).isNull();
    }

    // ------------------------------------------------------------ Fehler am Feld

    @Test
    void ungueltigePasswoerterWerdenAmFeldGemeldet() throws Exception {
        Gast anna = gast("anna@x.ch", Sprache.DE);
        link(anna.konto(), TOKEN, Duration.ofDays(14));

        HttpResponse<String> kurz = setzen("kurz", "kurz", "de");
        assertThat(kurz.statusCode()).isEqualTo(200);
        assertThat(kurz.body())
                .contains("Das Passwort braucht mindestens 10 Zeichen.")
                .contains("id=\"passwort-fehler\"")
                .contains("aria-describedby=\"passwort-hinweis passwort-fehler\"")
                .containsPattern("id=\"passwort\" name=\"passwort\"[^>]*aria-invalid=\"true\"[^>]*autofocus")
                .doesNotContain("wiederholung-fehler", "value=\"kurz\"");

        HttpResponse<String> ungleich = setzen(PASSWORT, PASSWORT + "!", "de");
        assertThat(ungleich.statusCode()).isEqualTo(200);
        assertThat(ungleich.body())
                .contains("Die beiden Passwörter stimmen nicht überein.")
                .containsPattern("id=\"wiederholung\" name=\"wiederholung\"[^>]*aria-invalid=\"true\""
                        + " aria-describedby=\"wiederholung-fehler\"[^>]*autofocus")
                .doesNotContainPattern("id=\"passwort\" name=\"passwort\"[^>]*autofocus")
                .doesNotContain("passwort-fehler", PASSWORT);

        String zuLang = "a".repeat(73);
        assertThat(setzen(zuLang, zuLang, "de").body()).contains("Das Passwort ist zu lang.");

        // Fehler in der angezeigten Sprache (Profilsprache oder Umschalter), nicht in der des Cookies.
        assertThat(setzen("kurz", "kurz", "fr").body())
                .contains("<html lang=\"fr-CH\"")
                .contains("Le mot de passe doit comporter au moins 10 caractères.");

        assertThat(passwortHash(anna.konto())).isNull();
        assertThat(jdbc.queryForMap("SELECT eingeloest_am FROM magic_link").get("eingeloest_am")).isNull();
        assertThat(gast.get("/link/" + TOKEN).statusCode()).isEqualTo(200);
    }

    // ------------------------------------------------------------ Setzen

    @Test
    void setzenMeldetAnUndFuehrtAufGast(CapturedOutput ausgabe) throws Exception {
        Gast anna = gast("anna@x.ch", Sprache.DE);
        link(anna.konto(), TOKEN, Duration.ofDays(14));
        HttpResponse<String> seite = gast.get("/link/" + TOKEN);
        String vorher = gast.cookie("JSESSIONID").orElseThrow();

        HttpResponse<String> antwort = gast.post("/link/" + TOKEN, Map.of(
                "passwort", PASSWORT, "wiederholung", PASSWORT, "anzeigesprache", "de", "_csrf", csrf(seite)));

        assertThat(antwort.statusCode()).isEqualTo(302);
        assertThat(ort(antwort)).isEqualTo(KONTEXT + "/");
        assertThat(gast.cookie("JSESSIONID").orElseThrow()).as("neue Session-ID").isNotEqualTo(vorher);

        HttpResponse<String> start = gast.get("/");
        assertThat(start.statusCode()).isEqualTo(200);
        assertThat(start.body())
                .contains("<title>Jana &amp; Claudio – Wir heiraten</title>")
                .contains("<p class=\"gast-gruss\">Willkommen, Anna!</p>")
                .contains(">Schön, dass ihr da seid!</p>")
                .contains("action=\"/produktion/logout\"")
                .contains(">Abmelden</button>")
                .doesNotContain("gast-eyebrow", "??");
        assertThat(csrf(start)).as("neues CSRF-Token nach der Anmeldung").isNotEqualTo(csrf(seite));

        assertThat(passwortEncoder.matches(PASSWORT, passwortHash(anna.konto()))).isTrue();
        assertThat(jdbc.queryForMap("SELECT eingeloest_am FROM magic_link").get("eingeloest_am")).isNotNull();

        // Derselbe Link nochmals: nicht mehr gueltig; wer schon angemeldet ist, sieht kein "Anmelden".
        HttpResponse<String> nochmals = gast.get("/link/" + TOKEN);
        assertThat(nochmals.statusCode()).isEqualTo(410);
        assertThat(nochmals.body()).contains(UNGUELTIG, ">Abmelden</button>")
                .doesNotContain("/produktion/login", ">Anmelden<");

        // Gaeste-Liste: "Passwort gesetzt", kein Menuepunkt "Neuen Link senden".
        Browser admin = adminAngemeldet();
        String liste = admin.get("/admin/gaeste").body();
        assertThat(liste).contains("Passwort gesetzt").doesNotContain("Neuen Link senden");

        assertThat(ausgabe.getAll()).contains("Passwort fuer Konto " + anna.konto() + " gesetzt")
                .doesNotContain(TOKEN, PASSWORT, "anna@x.ch");
    }

    @Test
    void doppelterPostGibt410() throws Exception {
        Gast anna = gast("anna@x.ch", Sprache.DE);
        link(anna.konto(), TOKEN, Duration.ofDays(14));
        HttpResponse<String> seite = gast.get("/link/" + TOKEN);
        String token = csrf(seite);

        assertThat(gast.post("/link/" + TOKEN, Map.of(
                "passwort", PASSWORT, "wiederholung", PASSWORT, "_csrf", token)).statusCode()).isEqualTo(302);

        // Zweiter Browser (anderer Gast am selben Link) mit eigener Session.
        Browser zweiter = Browser.http(port, KONTEXT);
        String zweitesToken = csrf(zweiter.get("/login"));
        HttpResponse<String> nochmals = zweiter.post("/link/" + TOKEN, Map.of(
                "passwort", "Anderes-Passwort-9", "wiederholung", "Anderes-Passwort-9", "_csrf", zweitesToken));
        assertThat(nochmals.statusCode()).isEqualTo(410);
        assertThat(nochmals.body()).contains(UNGUELTIG);
        assertThat(passwortEncoder.matches(PASSWORT, passwortHash(anna.konto()))).isTrue();
    }

    @Test
    void spaeterLoginGastAufGastUndAdminAufAdmin() throws Exception {
        Gast anna = gast("anna@x.ch", Sprache.DE);
        link(anna.konto(), TOKEN, Duration.ofDays(14));
        gast.post("/link/" + TOKEN, Map.of(
                "passwort", PASSWORT, "wiederholung", PASSWORT, "_csrf", csrf(gast.get("/link/" + TOKEN))));

        HttpResponse<String> abmelden = gast.post("/logout", Map.of("_csrf", csrf(gast.get("/"))));
        assertThat(ort(abmelden)).isEqualTo(KONTEXT + "/login?abgemeldet");
        assertThat(ort(gast.get("/gast"))).endsWith(KONTEXT + "/login");

        Browser spaeter = Browser.http(port, KONTEXT);
        HttpResponse<String> login = spaeter.post("/login", Map.of(
                "email", "Anna@X.ch", "passwort", PASSWORT, "_csrf", csrf(spaeter.get("/login"))));
        assertThat(ort(login)).isEqualTo(KONTEXT + "/");

        Browser admin = Browser.http(port, KONTEXT);
        HttpResponse<String> adminLogin = admin.post("/login", Map.of("email", Testdaten.ADMIN_EMAIL,
                "passwort", Testdaten.ADMIN_PASSWORT, "_csrf", csrf(admin.get("/login"))));
        assertThat(ort(adminLogin)).isEqualTo(KONTEXT + "/admin");
    }

    @Test
    void gaesteSeiteNachDemSetzenInDerSpracheDerLinkSeite() throws Exception {
        // Browser auf Deutsch, Profil Italienisch: die Sprache der Link-Seite gilt weiter.
        Gast anna = gast("anna@x.ch", Sprache.IT);
        link(anna.konto(), TOKEN, Duration.ofDays(14));
        assertThat(setzen(PASSWORT, PASSWORT, "it").statusCode()).isEqualTo(302);
        assertThat(gast.get("/").body()).contains("<html lang=\"it-CH\"", ">Che bello che siate qui!</p>");

        // Auf der Link-Seite umgeschaltet: die gewaehlte Sprache gilt weiter, nicht das Profil.
        Gast berta = gast("berta@x.ch", Sprache.IT);
        link(berta.konto(), TOKEN + "2", Duration.ofDays(14));
        Browser zweiter = Browser.http(port, KONTEXT);
        HttpResponse<String> seite = zweiter.get("/link/" + TOKEN + "2?lang=en");
        zweiter.post("/link/" + TOKEN + "2", Map.of("passwort", PASSWORT, "wiederholung", PASSWORT,
                "anzeigesprache", "en", "_csrf", csrf(seite)));
        assertThat(zweiter.get("/").body()).contains("<html lang=\"en\"", ">We’re so glad you’re here!</p>");
    }

    @Test
    void loginUebernimmtProfilspracheNurOhneEigeneWahl() throws Exception {
        Gast anna = gast("anna@x.ch", Sprache.IT);
        jdbc.update("UPDATE konto SET passwort_hash = ? WHERE id = ?", passwortEncoder.encode(PASSWORT), anna.konto());

        Browser ohneWahl = Browser.http(port, KONTEXT);
        ohneWahl.post("/login", Map.of(
                "email", "anna@x.ch", "passwort", PASSWORT, "_csrf", csrf(ohneWahl.get("/login"))));
        assertThat(ohneWahl.get("/").body()).contains("<html lang=\"it-CH\"", ">Che bello che siate qui!</p>");
        // Umschalten auf der Startseite bleibt fuer weitere Seiten.
        ohneWahl.get("/?lang=fr");
        assertThat(ohneWahl.get("/").body()).contains("<html lang=\"fr-CH\"");

        Browser mitWahl = Browser.http(port, KONTEXT);
        mitWahl.post("/login", Map.of(
                "email", "anna@x.ch", "passwort", PASSWORT, "_csrf", csrf(mitWahl.get("/login?lang=en"))));
        assertThat(mitWahl.get("/").body()).contains("<html lang=\"en\"");

        // Fehlgeschlagener Login verraet und merkt keine Sprache.
        Browser falsch = Browser.http(port, KONTEXT);
        falsch.post("/login", Map.of(
                "email", "anna@x.ch", "passwort", "falsch-falsch", "_csrf", csrf(falsch.get("/login"))));
        assertThat(falsch.cookie("sprache")).isEmpty();
    }

    @Test
    void sperrenBeendetDieNeueSession() throws Exception {
        Gast anna = gast("anna@x.ch", Sprache.DE);
        link(anna.konto(), TOKEN, Duration.ofDays(14));
        gast.post("/link/" + TOKEN, Map.of(
                "passwort", PASSWORT, "wiederholung", PASSWORT, "_csrf", csrf(gast.get("/link/" + TOKEN))));
        assertThat(ort(gast.get("/gast"))).isEqualTo(KONTEXT + "/");

        alsAdmin(() -> gaeste.sperren(anna.haushalt()));

        HttpResponse<String> danach = gast.get("/gast");
        assertThat(danach.statusCode()).isEqualTo(302);
        assertThat(ort(danach)).endsWith(KONTEXT + "/login");
    }

    // ------------------------------------------------------- abgelaufene Session

    @Test
    void postOhneSessionOderTokenFuehrtZurueckAufDenLink() throws Exception {
        Gast anna = gast("anna@x.ch", Sprache.DE);
        link(anna.konto(), TOKEN, Duration.ofDays(14));
        String altesToken = csrf(Browser.http(port, KONTEXT).get("/link/" + TOKEN));

        // Session abgelaufen: neuer Browser ohne Cookie, altes Token im Formular.
        HttpResponse<String> abgelaufen = gast.post("/link/" + TOKEN, Map.of(
                "passwort", PASSWORT, "wiederholung", PASSWORT, "_csrf", altesToken));
        assertThat(abgelaufen.statusCode()).isEqualTo(302);
        assertThat(ort(abgelaufen)).isEqualTo(KONTEXT + "/link/" + TOKEN);

        // Mit Session, aber ohne Token.
        gast.get("/link/" + TOKEN);
        HttpResponse<String> ohneToken = gast.post("/link/" + TOKEN, Map.of(
                "passwort", PASSWORT, "wiederholung", PASSWORT));
        assertThat(ohneToken.statusCode()).isEqualTo(302);
        assertThat(ort(ohneToken)).isEqualTo(KONTEXT + "/link/" + TOKEN);

        assertThat(passwortHash(anna.konto())).isNull();
        assertThat(gast.get("/link/" + TOKEN).statusCode()).isEqualTo(200);
    }

    // ----------------------------------------------------------------- Hilfen

    record Gast(long haushalt, long konto) {
    }

    private Gast gast(String email, Sprache sprache) {
        long haushalt = alsAdmin(() -> gaeste.erfassen(
                new GastDaten("Muster", "Anna", email, Set.of(Rolle.HOCHZEIT), sprache)).id());
        long konto = jdbc.queryForObject("SELECT konto_id FROM haushalt WHERE id = ?", Long.class, haushalt);
        return new Gast(haushalt, konto);
    }

    private static <T> T alsAdmin(Supplier<T> aktion) {
        SecurityContextHolder.getContext().setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                Testdaten.ADMIN_EMAIL, null, AuthorityUtils.createAuthorityList("ROLE_ADMINISTRATOR")));
        try {
            return aktion.get();
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    private HttpResponse<String> setzen(String passwort, String wiederholung, String anzeigesprache)
            throws Exception {
        HttpResponse<String> seite = gast.get("/link/" + TOKEN);
        return gast.post("/link/" + TOKEN, Map.of("passwort", passwort, "wiederholung", wiederholung,
                "anzeigesprache", anzeigesprache, "_csrf", csrf(seite)));
    }

    private Browser adminAngemeldet() throws Exception {
        Browser admin = Browser.http(port, KONTEXT);
        HttpResponse<String> login = admin.post("/login", Map.of("email", Testdaten.ADMIN_EMAIL,
                "passwort", Testdaten.ADMIN_PASSWORT, "_csrf", csrf(admin.get("/login"))));
        assertThat(login.statusCode()).isEqualTo(302);
        return admin;
    }

    private void link(long konto, String token, Duration gueltig) {
        Instant jetzt = Instant.now();
        Long max = jdbc.queryForObject("SELECT MAX(id) FROM magic_link", Long.class);
        jdbc.update("INSERT INTO magic_link (id, konto_id, token_hash, erstellt_am, gueltig_bis, ungueltig, version)"
                        + " VALUES (?, ?, ?, ?, ?, ?, 0)",
                (max == null ? 0 : max) + 1_000_000, konto, sha256(token), utc(jetzt.minus(Duration.ofDays(1))),
                utc(jetzt.plus(gueltig)), false);
    }

    private String passwortHash(long konto) {
        return jdbc.queryForObject("SELECT passwort_hash FROM konto WHERE id = ?", String.class, konto);
    }
}
