package ch.janaclaudio.hochzeit.common;

import static org.assertj.core.api.Assertions.assertThat;

import ch.janaclaudio.hochzeit.zugang.repository.Konto;
import ch.janaclaudio.hochzeit.zugang.repository.KontoRepository;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.testcontainers.mariadb.MariaDBContainer;

/**
 * Echter Form-Login ueber HTTP unter dem Vorschau-Kontextpfad (Story 1.4): CSRF, neutrale
 * Fehlermeldung, Weiterleitung nach Rolle und zur gespeicherten Zielseite, Session-Wechsel,
 * Admin-Sidebar, Logout per POST.
 */
@SpringBootTest(
        webEnvironment = WebEnvironment.RANDOM_PORT,
        properties = {
                "server.servlet.context-path=/produktion",
                "zugang.admin.email=admin@example.ch",
                "zugang.admin.passwort=" + LoginIT.ADMIN_PASSWORT})
@Import(LoginIT.Datenbank.class)
@ExtendWith(OutputCaptureExtension.class)
class LoginIT {

    static final String ADMIN_PASSWORT = "Admin-Passwort-1";
    private static final String GAST_EMAIL = "gast@example.ch";
    private static final String GAST_PASSWORT = "Gast-Passwort-1";
    private static final String KONTEXT = "/produktion";
    private static final Pattern CSRF = Pattern.compile("name=\"_csrf\" value=\"([^\"]+)\"");
    private static final Pattern SESSION = Pattern.compile("JSESSIONID=([^;]+)");
    private static final String FEHLER = "E-Mail oder Passwort stimmt nicht.";

    @TestConfiguration(proxyBeanMethods = false)
    static class Datenbank {

        @Bean
        @ServiceConnection
        MariaDBContainer datenbank() {
            return new MariaDBContainer("mariadb:10.11");
        }
    }

    private final HttpClient client = HttpClient.newHttpClient();

    @Value("${local.server.port}")
    private int port;

    @Autowired
    private KontoRepository konten;

    @Autowired
    private PasswordEncoder passwortEncoder;

    @BeforeEach
    void gastOhneRolle() {
        if (konten.findByEmail(GAST_EMAIL).isEmpty()) {
            konten.save(new Konto(GAST_EMAIL, passwortEncoder.encode(GAST_PASSWORT), Set.of(), Sprache.DE,
                    Instant.now()));
        }
    }

    // ------------------------------------------------------------ Login-Seite

    @Test
    void loginSeiteImGaestelayout() throws Exception {
        HttpResponse<String> antwort = get("/login?lang=fr", null);

        assertThat(antwort.statusCode()).isEqualTo(200);
        assertThat(antwort.body())
                .contains("<html lang=\"fr-CH\"")
                .contains("<body class=\"gast\">")
                .contains("class=\"gast-sprachen\"", "class=\"gast-fuss\"", "gast-login")
                .contains("action=\"/produktion/login\"")
                .contains("<label class=\"gast-formular__label\" for=\"email\">E-mail</label>")
                .contains("<label class=\"gast-formular__label\" for=\"passwort\">Mot de passe</label>")
                .contains("type=\"email\" id=\"email\" name=\"email\"")
                .contains("type=\"password\" id=\"passwort\" name=\"passwort\"")
                .doesNotContain("aria-invalid", "login-fehler", "/produktion/logout", "??");
        assertThat(csrf(antwort)).isNotBlank();
        assertThat(cookie(antwort, "JSESSIONID"))
                .contains("Path=/produktion")
                .contains("HttpOnly")
                .contains("SameSite=Lax");
    }

    @Test
    void falschesPasswortUndUnbekannteEmailGebenDieselbeMeldung(CapturedOutput ausgabe) throws Exception {
        Login falsch = login("Admin@Example.ch", "Falsches-Passwort-9");
        Login unbekannt = login("Niemand@Example.ch", ADMIN_PASSWORT);
        Login ohneRolleFalsch = login(GAST_EMAIL, "Anderes-Falsches-8");

        for (Login versuch : List.of(falsch, unbekannt, ohneRolleFalsch)) {
            assertThat(versuch.antwort().statusCode()).isEqualTo(302);
            assertThat(ort(versuch.antwort())).isEqualTo(KONTEXT + "/login?fehler");
        }
        String seite = get("/login?fehler", falsch.session()).body();
        assertThat(seite)
                .contains(FEHLER)
                .contains("id=\"login-fehler\"")
                .contains("aria-describedby=\"login-fehler\"")
                .contains("aria-invalid=\"true\"")
                .doesNotContain("admin@example.ch");
        assertThat(get("/login?fehler&lang=en", null).body()).contains("Email or password is incorrect.");
        assertThat(get("/admin", falsch.session()).statusCode()).isEqualTo(302);

        // Fehlversuche landen nie mit E-Mail oder Passwort im Log.
        assertThat(ausgabe.getAll())
                .doesNotContainIgnoringCase("admin@example.ch")
                .doesNotContainIgnoringCase("niemand@example.ch")
                .doesNotContainIgnoringCase(GAST_EMAIL)
                .doesNotContain("Falsches-Passwort-9", "Anderes-Falsches-8", ADMIN_PASSWORT);
    }

    @Test
    void gesperrtesKontoKannSichNichtEinloggen() throws Exception {
        String email = "gesperrt@example.ch";
        if (konten.findByEmail(email).isEmpty()) {
            Konto konto = new Konto(email, passwortEncoder.encode(GAST_PASSWORT), Set.of(Rolle.HOCHZEIT), Sprache.DE,
                    Instant.now());
            konto.sperren();
            konten.save(konto);
        }

        Login login = login(email, GAST_PASSWORT);

        assertThat(login.antwort().statusCode()).isEqualTo(302);
        assertThat(ort(login.antwort())).isEqualTo(KONTEXT + "/login?gesperrt");
        assertThat(get("/login?gesperrt", login.session()).body())
                .contains("Euer Konto ist gesperrt. Bitte meldet euch bei uns.")
                .doesNotContain(FEHLER);
        assertThat(get("/", login.session()).body()).doesNotContain("/produktion/logout");
    }

    @Test
    void abgelaufeneSessionFuehrtZurueckZumLogin() throws Exception {
        String altesToken = csrf(get("/login", null));

        // Session-Cookie weg (abgelaufen), Formular mit dem alten Token absenden.
        HttpResponse<String> login = post("/login",
                Map.of("email", "admin@example.ch", "passwort", ADMIN_PASSWORT, "_csrf", altesToken), null);
        assertThat(login.statusCode()).isEqualTo(302);
        assertThat(ort(login)).isEqualTo(KONTEXT + "/login");

        HttpResponse<String> logout = post("/logout", Map.of("_csrf", altesToken), null);
        assertThat(logout.statusCode()).isEqualTo(302);
        assertThat(ort(logout)).isEqualTo(KONTEXT + "/login?abgemeldet");

        // Ohne Token bleibt es bei 403, auch auf anderen Pfaden mit altem Token.
        assertThat(post("/login", Map.of("email", "x@example.ch", "passwort", "y"), null).statusCode())
                .isEqualTo(403);
        assertThat(post("/datenschutz", Map.of("_csrf", altesToken), null).statusCode()).isEqualTo(403);
    }

    @Test
    void loginOhneCsrfGibt403() throws Exception {
        HttpResponse<String> antwort = post("/login",
                Map.of("email", "admin@example.ch", "passwort", ADMIN_PASSWORT), null);

        assertThat(antwort.statusCode()).isEqualTo(403);
        assertThat(antwort.body()).contains("Diese Seite ist für euch nicht freigeschaltet.");
    }

    // ------------------------------------------------- Weiterleitung, Session

    @Test
    void adminLandetAufAdminMitNeuerSession() throws Exception {
        Login login = login(" Admin@Example.CH ", ADMIN_PASSWORT);

        assertThat(login.antwort().statusCode()).isEqualTo(302);
        assertThat(ort(login.antwort())).isEqualTo(KONTEXT + "/admin");
        assertThat(login.session()).isNotEqualTo(login.vorher());

        HttpResponse<String> admin = get("/admin", login.session());
        assertThat(admin.statusCode()).isEqualTo(200);
        assertThat(admin.body())
                .contains("<body class=\"admin\">")
                .contains("<h1 class=\"admin-seitentitel\">Übersicht</h1>")
                .contains("Diese Seite folgt in einer späteren Version.")
                .contains("action=\"/produktion/logout\"")
                .doesNotContain("??");
        assertThat(csrf(admin)).isNotBlank();
    }

    @Test
    void sidebarOeffnetJedeSeiteMitAktivemEintrag() throws Exception {
        String session = login("admin@example.ch", ADMIN_PASSWORT).session();
        Map<String, String> seiten = new LinkedHashMap<>();
        seiten.put("/admin", "Übersicht");
        seiten.put("/admin/gaeste", "Gäste");
        seiten.put("/admin/rueckmeldungen", "Rückmeldungen");
        seiten.put("/admin/wunschliste", "Wunschliste");
        seiten.put("/admin/fotos", "Fotos");
        seiten.put("/admin/rundmail", "Rundmail");
        seiten.put("/admin/einstellungen", "Einstellungen");

        String uebersicht = get("/admin", session).body();
        for (String pfad : seiten.keySet()) {
            assertThat(uebersicht).contains("href=\"" + KONTEXT + pfad + "\"");
        }
        for (Map.Entry<String, String> seite : seiten.entrySet()) {
            HttpResponse<String> antwort = get(seite.getKey(), session);
            assertThat(antwort.statusCode()).as(seite.getKey()).isEqualTo(200);
            String html = antwort.body();
            assertThat(html).as(seite.getKey())
                    .contains("<title>" + seite.getValue() + " · Jana &amp; Claudio · Admin</title>")
                    .contains("<h1 class=\"admin-seitentitel\">" + seite.getValue() + "</h1>")
                    .contains(seite.getKey().equals("/admin/einstellungen") ? "id=\"anmeldeschluss-titel\"" : "empty-title");
            Matcher aktiv = Pattern.compile(
                    "<li class=\"nav-item active\">\\s*<a class=\"nav-link\" href=\"([^\"]+)\" aria-current=\"page\">")
                    .matcher(html);
            assertThat(aktiv.find()).as(seite.getKey()).isTrue();
            assertThat(aktiv.group(1)).isEqualTo(KONTEXT + seite.getKey());
            assertThat(Pattern.compile("nav-item active").matcher(html).results().count()).isEqualTo(1);
        }
    }

    @Test
    void anonymAufAdminZumLoginUndDanachZurueck() throws Exception {
        HttpResponse<String> anonym = get("/admin/gaeste", null);
        assertThat(anonym.statusCode()).isEqualTo(302);
        assertThat(ort(anonym)).endsWith(KONTEXT + "/login");
        String session = sessionAus(anonym, null);

        Login login = login(session, "admin@example.ch", ADMIN_PASSWORT);
        assertThat(login.antwort().statusCode()).isEqualTo(302);
        assertThat(ort(login.antwort())).contains(KONTEXT + "/admin/gaeste");
        assertThat(get("/admin/gaeste", login.session()).statusCode()).isEqualTo(200);
    }

    @Test
    void gastOhneRolleLandetAufDerStartseiteUndBekommt403ImAdmin() throws Exception {
        Login login = login(GAST_EMAIL, GAST_PASSWORT);
        assertThat(ort(login.antwort())).isEqualTo(KONTEXT + "/");
        assertThat(ort(get("/gast", login.session()))).isEqualTo(KONTEXT + "/");

        HttpResponse<String> admin = get("/admin/gaeste", login.session());
        assertThat(admin.statusCode()).isEqualTo(403);
        assertThat(admin.body())
                .contains("<body class=\"gast\">")
                .contains("Diese Seite ist für euch nicht freigeschaltet.")
                .contains("action=\"/produktion/logout\"");
    }

    // ----------------------------------------------------------------- Logout

    @Test
    void footerZeigtAbmeldenNurEingeloggt() throws Exception {
        assertThat(get("/", null).body()).doesNotContain("/produktion/logout", "Abmelden");

        String session = login("admin@example.ch", ADMIN_PASSWORT).session();
        HttpResponse<String> start = get("/?lang=it", session);
        assertThat(start.body())
                .contains("class=\"gast-fuss__abmelden\" method=\"post\" action=\"/produktion/logout\"")
                .contains(">Esci</button>");
        assertThat(csrf(start)).isNotBlank();
    }

    @Test
    void abmeldenPerPostMitToken() throws Exception {
        String session = login("admin@example.ch", ADMIN_PASSWORT).session();
        String token = csrf(get("/admin", session));

        HttpResponse<String> ohneToken = post("/logout", Map.of(), session);
        assertThat(ohneToken.statusCode()).isEqualTo(403);
        assertThat(get("/admin", session).statusCode()).isEqualTo(200);

        HttpResponse<String> abmelden = post("/logout", Map.of("_csrf", token), session);
        assertThat(abmelden.statusCode()).isEqualTo(302);
        assertThat(ort(abmelden)).isEqualTo(KONTEXT + "/login?abgemeldet");

        assertThat(get("/login?abgemeldet", null).body()).contains("Ihr seid abgemeldet.").doesNotContain(FEHLER);
        HttpResponse<String> danach = get("/admin", session);
        assertThat(danach.statusCode()).isEqualTo(302);
        assertThat(ort(danach)).endsWith(KONTEXT + "/login");
    }

    @Test
    void logoutPerGetGibtEsNicht() throws Exception {
        String session = login("admin@example.ch", ADMIN_PASSWORT).session();

        assertThat(get("/logout", session).statusCode()).isEqualTo(404);
        assertThat(get("/admin", session).statusCode()).isEqualTo(200);
    }

    // ----------------------------------------------------------------- Hilfen

    /** Ergebnis eines Login-Versuchs: Antwort, Session davor und danach. */
    record Login(HttpResponse<String> antwort, String vorher, String session) {
    }

    private Login login(String email, String passwort) throws IOException, InterruptedException {
        return login(null, email, passwort);
    }

    private Login login(String session, String email, String passwort) throws IOException, InterruptedException {
        HttpResponse<String> seite = get("/login", session);
        String vorher = sessionAus(seite, session);
        HttpResponse<String> antwort = post("/login",
                Map.of("email", email, "passwort", passwort, "_csrf", csrf(seite)), vorher);
        return new Login(antwort, vorher, sessionAus(antwort, vorher));
    }

    private static String csrf(HttpResponse<String> antwort) {
        Matcher m = CSRF.matcher(antwort.body());
        assertThat(m.find()).as("CSRF-Token im Formular").isTrue();
        return m.group(1);
    }

    private static String cookie(HttpResponse<String> antwort, String name) {
        return antwort.headers().allValues("Set-Cookie").stream()
                .filter(c -> c.startsWith(name + "="))
                .findFirst()
                .orElseThrow(() -> new AssertionError("Cookie " + name + " fehlt"));
    }

    /** Neue Session aus {@code Set-Cookie}, sonst die bisherige. */
    private static String sessionAus(HttpResponse<String> antwort, String bisher) {
        return antwort.headers().allValues("Set-Cookie").stream()
                .map(SESSION::matcher)
                .filter(Matcher::lookingAt)
                .map(m -> m.group(1))
                .findFirst()
                .orElse(bisher);
    }

    private static String ort(HttpResponse<String> antwort) {
        return antwort.headers().firstValue("Location").orElseThrow();
    }

    private HttpResponse<String> get(String pfad, String session) throws IOException, InterruptedException {
        return client.send(anfrage(pfad, session).GET().build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> post(String pfad, Map<String, String> formular, String session)
            throws IOException, InterruptedException {
        String body = formular.entrySet().stream()
                .map(e -> URLEncoder.encode(e.getKey(), StandardCharsets.UTF_8) + "="
                        + URLEncoder.encode(e.getValue(), StandardCharsets.UTF_8))
                .collect(Collectors.joining("&"));
        HttpRequest anfrage = anfrage(pfad, session)
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        return client.send(anfrage, HttpResponse.BodyHandlers.ofString());
    }

    private HttpRequest.Builder anfrage(String pfad, String session) {
        HttpRequest.Builder anfrage = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + KONTEXT + pfad))
                .header("Accept", "text/html,*/*")
                .header("Accept-Language", "de");
        if (session != null) {
            anfrage.header("Cookie", "JSESSIONID=" + session);
        }
        return anfrage;
    }
}
