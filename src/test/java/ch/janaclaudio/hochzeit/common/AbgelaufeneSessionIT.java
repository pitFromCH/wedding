package ch.janaclaudio.hochzeit.common;

import static org.assertj.core.api.Assertions.assertThat;

import ch.janaclaudio.hochzeit.gaeste.service.GaesteVerwaltung;
import ch.janaclaudio.hochzeit.gaeste.service.GastAnsicht;
import ch.janaclaudio.hochzeit.gaeste.service.GastDaten;
import ch.janaclaudio.hochzeit.testbasis.MariaDbKontext;
import ch.janaclaudio.hochzeit.testbasis.Testdaten;
import ch.janaclaudio.hochzeit.zugang.repository.Konto;
import ch.janaclaudio.hochzeit.zugang.repository.KontoRepository;
import java.io.ByteArrayOutputStream;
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
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.context.support.WithMockUser;

/**
 * Abgelaufene Session beim Absenden eines Formulars unter {@code /admin} bzw. {@code /gast} (Retro
 * Epic 2, Item 1) ueber echtes HTTP: 302 auf {@code /login?abgelaufen} statt 403, nichts wird
 * ausgefuehrt, nach dem Login zurueck auf die gepruefte Formularseite aus dem {@code Referer}.
 * Ohne Token, mit falschem Token, unter {@code /api} und auf oeffentlichen Pfaden bleibt es bei 403.
 */
@SpringBootTest(
        webEnvironment = WebEnvironment.RANDOM_PORT,
        properties = {
                "server.servlet.context-path=/produktion",
                Testdaten.ADMIN_EMAIL_PROPERTY,
                Testdaten.ADMIN_PASSWORT_PROPERTY})
@Import(MariaDbKontext.class)
// Nur fuer den direkten Service-Aufruf im @BeforeEach (GaesteVerwaltung ist @PreAuthorize ADMINISTRATOR);
// die HTTP-Anfragen laufen in Server-Threads und melden sich selbst per Form-Login an.
@WithMockUser(roles = "ADMINISTRATOR")
class AbgelaufeneSessionIT {

    private static final String KONTEXT = "/produktion";
    private static final String ABGELAUFEN = KONTEXT + "/login?abgelaufen";
    private static final String HINWEIS = "Eure Sitzung ist abgelaufen. Bitte meldet euch neu an.";
    private static final String GAST_EMAIL = "hochzeitsgast@example.ch";
    private static final String GAST_PASSWORT = "Gast-Passwort-1";
    private static final Pattern CSRF = Pattern.compile("name=\"_csrf\" value=\"([^\"]+)\"");
    private static final Pattern SESSION = Pattern.compile("JSESSIONID=([^;]+)");

    private final HttpClient client = HttpClient.newHttpClient();

    @Value("${local.server.port}")
    private int port;

    @Autowired
    private GaesteVerwaltung gaeste;

    @Autowired
    private KontoRepository konten;

    @Autowired
    private PasswordEncoder passwortEncoder;

    @Autowired
    private JdbcTemplate jdbc;

    private long gastId;

    @BeforeEach
    void einGast() {
        Testdaten.leereGaeste(jdbc);
        gastId = gaeste.erfassen(new GastDaten("Muster", "Anna", "anna@example.ch", Set.of(Rolle.HOCHZEIT),
                Sprache.DE)).id();
    }

    // ------------------------------------------------------ Admin-Formulare

    @Test
    void sperrenMitAbgelaufenerSessionFuehrtZumLoginUndZurueck() throws Exception {
        String formularseite = "/admin/gaeste/" + gastId + "/sperren";
        String token = csrf(get(formularseite, adminSession()));

        // Session-Cookie weg (abgelaufen), Formular mit dem alten Token absenden.
        HttpResponse<String> antwort = post(formularseite, Map.of("_csrf", token), null, referer(formularseite));

        assertThat(antwort.statusCode()).isEqualTo(302);
        assertThat(ort(antwort)).isEqualTo(ABGELAUFEN);
        assertThat(gast().gesperrt()).as("nicht gesperrt").isFalse();

        String session = sessionAus(antwort, null);
        HttpResponse<String> login = get("/login?abgelaufen", session);
        assertThat(login.body()).contains("<p class=\"gast-login__hinweis\" role=\"status\">" + HINWEIS + "</p>");

        HttpResponse<String> erneut = login(session, login, Testdaten.ADMIN_EMAIL, Testdaten.ADMIN_PASSWORT);
        assertThat(erneut.statusCode()).isEqualTo(302);
        assertThat(ort(erneut)).isEqualTo(KONTEXT + formularseite);
        assertThat(get(formularseite, sessionAus(erneut, session)).statusCode()).isEqualTo(200);
    }

    @Test
    void alleAdminFormulareFuehrenZumLoginOhneWirkung() throws Exception {
        String token = csrf(get("/admin/gaeste/" + gastId, adminSession()));
        Map<String, Map<String, String>> formulare = new LinkedHashMap<>();
        formulare.put("/admin/gaeste/neu", Map.of("_csrf", token, "name", "Neu", "vorname", "Nora",
                "email", "nora@example.ch", "sprache", "DE"));
        formulare.put("/admin/gaeste/" + gastId, Map.of("_csrf", token, "name", "Anders", "vorname", "Anna",
                "email", "anna@example.ch", "sprache", "DE"));
        formulare.put("/admin/gaeste/" + gastId + "/sperren", Map.of("_csrf", token));
        formulare.put("/admin/gaeste/" + gastId + "/reaktivieren", Map.of("_csrf", token));
        formulare.put("/admin/gaeste/" + gastId + "/loeschen", Map.of("_csrf", token));
        formulare.put("/admin/gaeste/import/uebernehmen", Map.of("_csrf", token));
        formulare.put("/admin", Map.of("_csrf", token));

        for (Map.Entry<String, Map<String, String>> formular : formulare.entrySet()) {
            HttpResponse<String> antwort = post(formular.getKey(), formular.getValue(), null, null);
            assertThat(antwort.statusCode()).as(formular.getKey()).isEqualTo(302);
            assertThat(ort(antwort)).as(formular.getKey()).isEqualTo(ABGELAUFEN);
        }
        assertThat(gast()).extracting(GastAnsicht::name, GastAnsicht::gesperrt).containsExactly("Muster", false);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM haushalt", Integer.class)).isEqualTo(1);
    }

    @Test
    void importUploadMitAbgelaufenerSessionImportiertNichts() throws Exception {
        String formularseite = "/admin/gaeste/import";
        String token = csrf(get(formularseite, adminSession()));
        String csv = "Name;Vorname;E-Mail;Sprache;Apéro;Hochzeit;Ferien;Wunschliste\n"
                + "Neu;Nina;nina@example.ch;DE;;x;;\n";

        HttpResponse<String> antwort = multipart(formularseite, token, csv.getBytes(StandardCharsets.UTF_8),
                referer(formularseite));

        assertThat(antwort.statusCode()).isEqualTo(302);
        assertThat(ort(antwort)).isEqualTo(ABGELAUFEN);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM haushalt", Integer.class)).isEqualTo(1);

        String session = sessionAus(antwort, null);
        HttpResponse<String> erneut = login(session, get("/login?abgelaufen", session),
                Testdaten.ADMIN_EMAIL, Testdaten.ADMIN_PASSWORT);
        assertThat(ort(erneut)).isEqualTo(KONTEXT + formularseite);
    }

    // ----------------------------------------------------------- Gastbereich

    @Test
    void gastFormularFuehrtZumLoginUndZurueck() throws Exception {
        gastMitPasswort();
        String formularseite = "/gast/irgendwas";
        String token = csrf(get("/login", null));

        HttpResponse<String> antwort = post(formularseite, Map.of("_csrf", token), null, referer(formularseite));
        assertThat(antwort.statusCode()).isEqualTo(302);
        assertThat(ort(antwort)).isEqualTo(ABGELAUFEN);

        String session = sessionAus(antwort, null);
        HttpResponse<String> erneut = login(session, get("/login?abgelaufen", session), GAST_EMAIL, GAST_PASSWORT);
        assertThat(ort(erneut)).isEqualTo(KONTEXT + formularseite);
    }

    @Test
    void adminZielGiltNichtFuerGaeste() throws Exception {
        gastMitPasswort();
        String token = csrf(get("/login", null));

        HttpResponse<String> antwort = post("/admin/gaeste/" + gastId + "/sperren", Map.of("_csrf", token), null,
                referer("/admin/gaeste"));
        String session = sessionAus(antwort, null);
        HttpResponse<String> erneut = login(session, get("/login?abgelaufen", session), GAST_EMAIL, GAST_PASSWORT);

        assertThat(ort(erneut)).isEqualTo(KONTEXT + "/gast");
    }

    // ------------------------------------------------------- Referer verworfen

    @Test
    void fremderOderUngueltigerRefererFuehrtNachDemLoginAufAdmin() throws Exception {
        String token = csrf(get("/login", null));
        List<String> referer = List.of(
                "https://boese.example/admin",
                "https://boese.example" + KONTEXT + "/admin/gaeste",
                "http://127.0.0.1:" + port + KONTEXT + "/datenschutz",
                "http://127.0.0.1:" + port + KONTEXT + "/admin/../login",
                "http://127.0.0.1:" + port + KONTEXT + "/admin/%2e%2e/login",
                "http://127.0.0.1:" + port + "/admin/gaeste",
                "kein uri");
        for (String r : referer) {
            HttpResponse<String> antwort = post("/admin/gaeste/" + gastId + "/sperren", Map.of("_csrf", token),
                    null, r);
            assertThat(ort(antwort)).as(r).isEqualTo(ABGELAUFEN);
            String session = sessionAus(antwort, null);
            HttpResponse<String> erneut = login(session, get("/login?abgelaufen", session),
                    Testdaten.ADMIN_EMAIL, Testdaten.ADMIN_PASSWORT);
            assertThat(ort(erneut)).as(r).isEqualTo(KONTEXT + "/admin");
        }

        // Ohne Referer ebenso.
        HttpResponse<String> ohne = post("/admin/gaeste/neu", Map.of("_csrf", token), null, null);
        String session = sessionAus(ohne, null);
        HttpResponse<String> erneut = login(session, get("/login?abgelaufen", session),
                Testdaten.ADMIN_EMAIL, Testdaten.ADMIN_PASSWORT);
        assertThat(ort(erneut)).isEqualTo(KONTEXT + "/admin");
    }

    // ------------------------------------------------------------ Login-Seite

    @Test
    void hinweisInAllenSprachenNieZusammenMitFehler() throws Exception {
        assertThat(get("/login?abgelaufen&lang=fr", null).body())
                .contains("Votre session a expiré. Veuillez vous reconnecter.");
        assertThat(get("/login?abgelaufen&lang=it", null).body())
                .contains("La vostra sessione è scaduta. Accedete di nuovo.");
        assertThat(get("/login?abgelaufen&lang=en", null).body())
                .contains("Your session has expired. Please log in again.");
        assertThat(get("/login?abgelaufen&fehler", null).body())
                .contains("E-Mail oder Passwort stimmt nicht.")
                .doesNotContain(HINWEIS);
        assertThat(get("/login", null).body()).doesNotContain(HINWEIS);
        assertThat(get("/login?abgemeldet&abgelaufen", null).body())
                .contains("Ihr seid abgemeldet.")
                .doesNotContain(HINWEIS);
    }

    // --------------------------------------------------------- Bleibt bei 403

    @Test
    void ohneTokenFalschesTokenApiUndOeffentlichBleiben403() throws Exception {
        String token = csrf(get("/login", null));

        assertThat(post("/admin/gaeste/neu", Map.of("name", "X"), null, null).statusCode()).isEqualTo(403);
        assertThat(post("/api/x", Map.of("_csrf", token), null, null).statusCode()).isEqualTo(403);
        assertThat(post("/datenschutz", Map.of("_csrf", token), null, null).statusCode()).isEqualTo(403);
        // Pfadgrenze: nur /admin, /admin/..., /gast, /gast/..., nicht jeder Pfad mit diesem Anfang.
        assertThat(post("/administrator", Map.of("_csrf", token), null, null).statusCode()).isEqualTo(403);
        assertThat(post("/gastx", Map.of("_csrf", token), null, null).statusCode()).isEqualTo(403);

        String admin = adminSession();
        // Formularseite laden: Erst dann steht ein Token in der Session (sonst MissingCsrfToken).
        assertThat(csrf(get("/admin/gaeste/" + gastId + "/sperren", admin))).isNotBlank();
        HttpResponse<String> falsch = post("/admin/gaeste/" + gastId + "/sperren", Map.of("_csrf", "falsch"),
                admin, referer("/admin/gaeste/" + gastId + "/sperren"));
        assertThat(falsch.statusCode()).isEqualTo(403);
        assertThat(gast().gesperrt()).isFalse();
        assertThat(get("/admin", admin).statusCode()).as("Session bleibt gueltig").isEqualTo(200);
    }

    // ----------------------------------------------------------------- Hilfen

    private GastAnsicht gast() {
        return gaeste.finde(gastId).orElseThrow();
    }

    private void gastMitPasswort() {
        if (konten.findByEmail(GAST_EMAIL).isEmpty()) {
            konten.save(new Konto(GAST_EMAIL, passwortEncoder.encode(GAST_PASSWORT), Set.of(Rolle.HOCHZEIT),
                    Sprache.DE, Instant.now()));
        }
    }

    private String referer(String pfad) {
        return "http://127.0.0.1:" + port + KONTEXT + pfad;
    }

    private String adminSession() throws IOException, InterruptedException {
        HttpResponse<String> seite = get("/login", null);
        String session = sessionAus(seite, null);
        HttpResponse<String> antwort = login(session, seite, Testdaten.ADMIN_EMAIL, Testdaten.ADMIN_PASSWORT);
        assertThat(ort(antwort)).isEqualTo(KONTEXT + "/admin");
        return sessionAus(antwort, session);
    }

    private HttpResponse<String> login(String session, HttpResponse<String> seite, String email, String passwort)
            throws IOException, InterruptedException {
        return post("/login", Map.of("email", email, "passwort", passwort, "_csrf", csrf(seite)),
                sessionAus(seite, session), null);
    }

    private static String csrf(HttpResponse<String> antwort) {
        Matcher m = CSRF.matcher(antwort.body());
        assertThat(m.find()).as("CSRF-Token im Formular").isTrue();
        return m.group(1);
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
        return client.send(anfrage(pfad, session, null).GET().build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> post(String pfad, Map<String, String> formular, String session, String referer)
            throws IOException, InterruptedException {
        String body = formular.entrySet().stream()
                .map(e -> URLEncoder.encode(e.getKey(), StandardCharsets.UTF_8) + "="
                        + URLEncoder.encode(e.getValue(), StandardCharsets.UTF_8))
                .collect(Collectors.joining("&"));
        HttpRequest anfrage = anfrage(pfad, session, referer)
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        return client.send(anfrage, HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> multipart(String pfad, String token, byte[] datei, String referer)
            throws IOException, InterruptedException {
        String grenze = "----grenze7MA4YWxkTrZu0gW";
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        body.writeBytes(("--" + grenze + "\r\nContent-Disposition: form-data; name=\"_csrf\"\r\n\r\n" + token
                + "\r\n--" + grenze + "\r\nContent-Disposition: form-data; name=\"datei\"; filename=\"gaeste.csv\"\r\n"
                + "Content-Type: text/csv\r\n\r\n").getBytes(StandardCharsets.UTF_8));
        body.writeBytes(datei);
        body.writeBytes(("\r\n--" + grenze + "--\r\n").getBytes(StandardCharsets.UTF_8));
        HttpRequest anfrage = anfrage(pfad, null, referer)
                .header("Content-Type", "multipart/form-data; boundary=" + grenze)
                .POST(HttpRequest.BodyPublishers.ofByteArray(body.toByteArray()))
                .build();
        return client.send(anfrage, HttpResponse.BodyHandlers.ofString());
    }

    private HttpRequest.Builder anfrage(String pfad, String session, String referer) {
        HttpRequest.Builder anfrage = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + KONTEXT + pfad))
                .header("Accept", "text/html,*/*")
                .header("Accept-Language", "de");
        if (session != null) {
            anfrage.header("Cookie", "JSESSIONID=" + session);
        }
        if (referer != null) {
            anfrage.header("Referer", referer);
        }
        return anfrage;
    }
}
