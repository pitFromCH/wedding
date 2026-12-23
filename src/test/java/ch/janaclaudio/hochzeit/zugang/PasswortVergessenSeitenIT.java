package ch.janaclaudio.hochzeit.zugang;

import static ch.janaclaudio.hochzeit.common.Browser.csrf;
import static ch.janaclaudio.hochzeit.common.Browser.ort;
import static org.assertj.core.api.Assertions.assertThat;

import ch.janaclaudio.hochzeit.common.Browser;
import ch.janaclaudio.hochzeit.common.Rolle;
import ch.janaclaudio.hochzeit.common.Sprache;
import ch.janaclaudio.hochzeit.gaeste.service.GaesteVerwaltung;
import ch.janaclaudio.hochzeit.gaeste.service.GastAnsicht;
import ch.janaclaudio.hochzeit.gaeste.service.GastDaten;
import ch.janaclaudio.hochzeit.testbasis.Mailpit;
import ch.janaclaudio.hochzeit.testbasis.MailpitKontext;
import ch.janaclaudio.hochzeit.testbasis.MariaDbKontext;
import ch.janaclaudio.hochzeit.testbasis.Testdaten;
import ch.janaclaudio.hochzeit.testbasis.UhrKontext;
import ch.janaclaudio.hochzeit.testbasis.UhrKontext.StellbareUhr;
import ch.janaclaudio.hochzeit.versand.service.Versand;
import ch.janaclaudio.hochzeit.zugang.service.AdminKontoAnlage;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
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
import tools.jackson.databind.JsonNode;

/**
 * „Passwort vergessen“ ueber echtes HTTP unter {@code /produktion} mit Mailpit (Story 3.5): vom Link auf der
 * Login-Seite ueber die neutrale Antwort und die Mail bis zum neuen Passwort. Den Scheduler-Lauf loest
 * {@link #sendeOffene()} von Hand aus (Intervall 1 h).
 */
@SpringBootTest(
        webEnvironment = WebEnvironment.RANDOM_PORT,
        properties = {
                "server.servlet.context-path=/produktion",
                "app.basis-url=https://hochzeit.example",
                "app.versand.intervall=PT1H",
                Testdaten.ADMIN_EMAIL_PROPERTY,
                Testdaten.ADMIN_PASSWORT_PROPERTY})
@Import({MariaDbKontext.class, MailpitKontext.class, UhrKontext.class})
@ExtendWith(OutputCaptureExtension.class)
class PasswortVergessenSeitenIT {

    private static final String KONTEXT = "/produktion";
    private static final String PFAD = "/passwort-vergessen";
    private static final String EMAIL = "anna@x.ch";
    private static final String ALT = "Sonnenblume-42";
    private static final String NEU = "Mohnblume-4711";
    private static final String NEUTRAL =
            "Falls diese Adresse bei uns hinterlegt ist, bekommt ihr gleich eine E-Mail.";
    private static final String FELDFEHLER = "Bitte gebt eine gültige E-Mail-Adresse ein.";
    private static final Pattern LINK =
            Pattern.compile("https://hochzeit\\.example/produktion(/link/[A-Za-z0-9_-]{43})");

    @Value("${local.server.port}")
    private int port;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private GaesteVerwaltung gaeste;

    @Autowired
    private PasswordEncoder passwortEncoder;

    @Autowired
    private Versand versand;

    @Autowired
    private Mailpit mailpit;

    @Autowired
    private StellbareUhr uhr;

    @Autowired
    private AdminKontoAnlage adminKontoAnlage;

    @BeforeEach
    void leer() {
        Testdaten.leereGaeste(jdbc);
        mailpit.leeren();
    }

    @AfterEach
    void adminPasswortZurueck() {
        setzePasswort(Testdaten.ADMIN_EMAIL, Testdaten.ADMIN_PASSWORT);
    }

    // ------------------------------------------------------------ Seite

    @Test
    void loginSeiteFuehrtZumFormularInDerGewaehltenSprache() throws Exception {
        Browser browser = browser();
        assertThat(browser.get("/login").body())
                .contains("<a href=\"/produktion/passwort-vergessen\">Passwort vergessen?</a>");

        HttpResponse<String> seite = browser.get(PFAD);
        assertThat(seite.statusCode()).isEqualTo(200);
        assertThat(seite.body())
                .contains("<title>Passwort vergessen · Jana &amp; Claudio</title>")
                .contains("action=\"/produktion/passwort-vergessen\"", "type=\"email\" id=\"email\" name=\"email\"")
                .contains("href=\"/produktion/login\"")
                .doesNotContain("aria-invalid", "autofocus", NEUTRAL, "??");

        assertThat(browser.get(PFAD + "?gesendet&lang=fr").body())
                .contains("Si cette adresse est enregistrée chez nous, vous recevrez un e-mail dans un instant.");
        assertThat(browser.get(PFAD + "?gesendet&lang=it").body())
                .contains("Se questo indirizzo è registrato da noi, riceverete subito un’e-mail.");
        assertThat(browser.get(PFAD + "?gesendet&lang=en").body())
                .contains("<title>Forgot your password? · Jana &amp; Claudio</title>")
                .contains("If this address is registered with us, you’ll receive an email shortly.");
        assertThat(absenden(browser, "abc").body()).as("Fehler in der gewaehlten Sprache")
                .contains("Please enter a valid email address.");
    }

    @Test
    void leereOderUngueltigeAdresseWirdAmFeldGemeldet() throws Exception {
        for (String eingabe : new String[] {"", "   ", "abc", "a".repeat(250) + "@x.ch"}) {
            HttpResponse<String> antwort = absenden(browser(), eingabe);
            assertThat(antwort.statusCode()).as(eingabe).isEqualTo(200);
            assertThat(antwort.body())
                    .contains("id=\"email-fehler\" class=\"gast-formular__fehler\" role=\"alert\">" + FELDFEHLER
                            + "</p>")
                    .contains("aria-invalid=\"true\"", "aria-describedby=\"email-fehler\"", "autofocus")
                    .contains("value=\"" + eingabe.strip() + "\"")
                    .doesNotContain(NEUTRAL);
        }
        assertThat(auftraege()).isZero();
    }

    @Test
    void antwortIstFuerJedeAdresseGleich(CapturedOutput ausgabe) throws Exception {
        gast(EMAIL, Sprache.DE);
        setzePasswort(EMAIL, ALT);
        GastAnsicht gesperrt = gast("gesperrt@x.ch", Sprache.FR);
        setzePasswort("gesperrt@x.ch", ALT);
        alsAdmin(() -> gaeste.sperren(gesperrt.id()));
        GastAnsicht neu = gast("neu@x.ch", Sprache.DE);

        Set<String> seiten = new LinkedHashSet<>();
        for (String email : new String[] {"Anna@X.ch", EMAIL, "niemand@x.ch", "gesperrt@x.ch", "neu@x.ch"}) {
            Browser browser = browser();
            HttpResponse<String> antwort = absenden(browser, email);
            assertThat(antwort.statusCode()).as(email).isEqualTo(302);
            assertThat(ort(antwort)).as(email).isEqualTo(KONTEXT + PFAD + "?gesendet");
            HttpResponse<String> seite = browser.get(PFAD + "?gesendet");
            assertThat(seite.body()).contains("role=\"status\">" + NEUTRAL + "</p>")
                    .doesNotContain("name=\"email\"");
            seiten.add(seite.body().replaceAll("name=\"_csrf\" value=\"[^\"]+\"", ""));
        }
        assertThat(seiten).hasSize(1);

        assertThat(auftraege()).as("nur Anna, nur einmal").isEqualTo(1);
        sendeOffene();
        List<JsonNode> mails = mailpit.warteAuf(1);
        assertThat(mails).hasSize(1);
        assertThat(mails.getFirst().path("To").get(0).path("Address").asString()).isEqualTo(EMAIL);
        assertThat(alsAdmin(() -> gaeste.finde(neu.id()).orElseThrow().einladung())).isEqualTo("NICHT_EINGELADEN");
        assertThat(ausgabe.getAll()).doesNotContainIgnoringCase("@x.ch");
    }

    @Test
    void abgelaufeneSessionFuehrtZurueckZumFormular() throws Exception {
        String altesToken = csrf(browser().get(PFAD));

        HttpResponse<String> antwort = browser().post(PFAD, Map.of("email", EMAIL, "_csrf", altesToken));

        assertThat(antwort.statusCode()).isEqualTo(302);
        assertThat(ort(antwort)).isEqualTo(KONTEXT + PFAD);
    }

    // ------------------------------------------------------------ Mail

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            DE | de-CH | Neues Passwort setzen | Hallo | 14 Tage | einfach ignorieren
            FR | fr-CH | Choisir un nouveau mot de passe | Bonjour | 14 jours | simplement ignorer cet e-mail
            IT | it-CH | Impostare una nuova password | Ciao | 14 giorni | semplicemente ignorare questa e-mail
            EN | en | Set a new password | Hello | 14 days | simply ignore this email
            """)
    void mailInDerProfilsprache(Sprache sprache, String lang, String betreff, String anrede, String tage,
            String ignorieren) throws Exception {
        gast(EMAIL, sprache);
        setzePasswort(EMAIL, ALT);
        absenden(browser(), EMAIL);
        sendeOffene();

        JsonNode mail = mail();
        assertThat(mail.path("From").path("Name").asString()).isEqualTo("Jana & Claudio");
        assertThat(mail.path("Subject").asString()).isEqualTo(betreff);
        String html = mail.path("HTML").asString();
        String text = mail.path("Text").asString();
        assertThat(html)
                .contains("lang=\"" + lang + "\"", ">" + anrede + "</p>", tage, ignorieren, "src=\"cid:kopfbild\"")
                .doesNotContainPattern("<img[^>]+src=\"(?!cid:)")
                .doesNotContain("Anna", "??");
        assertThat(text).startsWith(anrede).contains(tage, ignorieren).doesNotContain("Anna", "<", "??");
        assertThat(html).contains("href=\"https://hochzeit.example/produktion" + link(mail) + "\"");
    }

    // ------------------------------------------------------------ Einloesen

    @Test
    void neuesPasswortErsetztDasAlteUndBeendetAndereSessions(CapturedOutput ausgabe) throws Exception {
        GastAnsicht vorher = gast(EMAIL, Sprache.DE);
        setzePasswort(EMAIL, ALT);
        Browser anderesGeraet = angemeldet(EMAIL, ALT);
        Browser diesesGeraet = angemeldet(EMAIL, ALT);
        absenden(diesesGeraet, EMAIL);
        sendeOffene();
        String link = link(mail());

        HttpResponse<String> antwort = einloesen(diesesGeraet, link, NEU);

        assertThat(antwort.statusCode()).isEqualTo(302);
        assertThat(ort(antwort)).isEqualTo(KONTEXT + "/gast");
        assertThat(diesesGeraet.get("/gast").statusCode()).as("hier eingeloggt").isEqualTo(200);
        assertThat(anderesGeraet.get("/gast").statusCode()).as("andere Session beendet").isEqualTo(302);
        assertThat(ort(login(browser(), EMAIL, ALT))).isEqualTo(KONTEXT + "/login?fehler");
        assertThat(ort(login(browser(), EMAIL, NEU))).isEqualTo(KONTEXT + "/gast");
        assertThat(browser().get(link).statusCode()).as("nur einmal verwendbar").isEqualTo(410);

        GastAnsicht nachher = alsAdmin(() -> gaeste.finde(vorher.id()).orElseThrow());
        assertThat(nachher.rollen()).isEqualTo(vorher.rollen());
        assertThat(nachher.name()).isEqualTo(vorher.name());
        assertThat(nachher.vorname()).isEqualTo(vorher.vorname());
        assertThat(nachher.email()).isEqualTo(vorher.email());
        assertThat(nachher.sprache()).isEqualTo(vorher.sprache());
        assertThat(ausgabe.getAll()).doesNotContainIgnoringCase(EMAIL)
                .doesNotContain(ALT, NEU, link.substring("/link/".length()));
    }

    @Test
    void inDerWartezeitNachDemSetzenSofortEingeloggt() throws Exception {
        gast(EMAIL, Sprache.DE);
        setzePasswort(EMAIL, ALT);
        for (int i = 0; i < 3; i++) {
            login(browser(), EMAIL, "Falsches-Passwort-9");
        }
        assertThat(ort(login(browser(), EMAIL, ALT))).isEqualTo(KONTEXT + "/login?wartezeit");
        absenden(browser(), EMAIL);
        sendeOffene();

        Browser gast = browser();
        assertThat(ort(einloesen(gast, link(mail()), NEU))).isEqualTo(KONTEXT + "/gast");

        assertThat(gast.get("/gast").statusCode()).isEqualTo(200);
        assertThat(jdbc.queryForObject("SELECT fehlversuche FROM konto WHERE email = ?", Integer.class, EMAIL))
                .isZero();
        assertThat(ort(login(browser(), EMAIL, NEU))).isEqualTo(KONTEXT + "/gast");
    }

    @Test
    void adminKontoLandetAufAdminUndBehaeltDasPasswortNachDemNeustart() throws Exception {
        absenden(browser(), Testdaten.ADMIN_EMAIL);
        sendeOffene();
        Browser admin = browser();

        assertThat(ort(einloesen(admin, link(mail()), NEU))).isEqualTo(KONTEXT + "/admin");

        assertThat(admin.get("/admin").statusCode()).isEqualTo(200);
        // Dasselbe wie beim Start der App.
        adminKontoAnlage.run(null);
        assertThat(ort(login(browser(), Testdaten.ADMIN_EMAIL, NEU))).isEqualTo(KONTEXT + "/admin");
        assertThat(ort(login(browser(), Testdaten.ADMIN_EMAIL, Testdaten.ADMIN_PASSWORT)))
                .isEqualTo(KONTEXT + "/login?fehler");
    }

    @Test
    void abgelaufenerErsterLinkUndZeitfenster() throws Exception {
        GastAnsicht gast = gast(EMAIL, Sprache.DE);
        alsAdmin(() -> gaeste.neuenLinkSenden(gast.id()));
        String ersterLink = link(mail());
        uhr.vor(Duration.ofDays(15));
        assertThat(browser().get(ersterLink).statusCode()).isEqualTo(410);
        mailpit.leeren();

        absenden(browser(), EMAIL);
        sendeOffene();
        String zweiterLink = link(mail());
        assertThat(browser().get(zweiterLink).statusCode()).isEqualTo(200);
        mailpit.leeren();

        absenden(browser(), EMAIL);
        assertThat(versand.sendeOffene()).as("im Zeitfenster").isZero();
        assertThat(browser().get(zweiterLink).statusCode()).isEqualTo(200);

        uhr.vor(Duration.ofMinutes(15));
        absenden(browser(), EMAIL);
        sendeOffene();
        assertThat(browser().get(zweiterLink).statusCode()).as("ersetzt").isEqualTo(410);
        assertThat(browser().get(link(mail())).statusCode()).isEqualTo(200);
    }

    // ----------------------------------------------------------------- Hilfen

    private Browser browser() {
        return Browser.http(port, KONTEXT);
    }

    private static HttpResponse<String> absenden(Browser browser, String email) throws Exception {
        return browser.post(PFAD, Map.of("email", email, "_csrf", csrf(browser.get(PFAD))));
    }

    private static HttpResponse<String> einloesen(Browser browser, String link, String passwort) throws Exception {
        return browser.post(link, Map.of("passwort", passwort, "wiederholung", passwort,
                "_csrf", csrf(browser.get(link))));
    }

    private static HttpResponse<String> login(Browser browser, String email, String passwort) throws Exception {
        return browser.post("/login",
                Map.of("email", email, "passwort", passwort, "_csrf", csrf(browser.get("/login"))));
    }

    private Browser angemeldet(String email, String passwort) throws Exception {
        Browser browser = browser();
        assertThat(ort(login(browser, email, passwort))).isEqualTo(KONTEXT + "/gast");
        assertThat(browser.get("/gast").statusCode()).isEqualTo(200);
        return browser;
    }

    private void sendeOffene() {
        assertThat(versand.sendeOffene()).isEqualTo(1);
    }

    /** Die einzige Mail in Mailpit. */
    private JsonNode mail() {
        List<JsonNode> mails = mailpit.warteAuf(1);
        assertThat(mails).hasSize(1);
        return mailpit.nachricht(mails.getFirst().path("ID").asString());
    }

    /** Pfad des Links (ohne Kontext) aus dem Text-Teil. */
    private static String link(JsonNode mail) {
        Matcher m = LINK.matcher(mail.path("Text").asString());
        assertThat(m.find()).as("Link im Text-Teil").isTrue();
        return m.group(1);
    }

    private long auftraege() {
        return jdbc.queryForObject("SELECT COUNT(*) FROM mail_auftrag", Long.class);
    }

    private void setzePasswort(String email, String passwort) {
        jdbc.update("UPDATE konto SET passwort_hash = ?, fehlversuche = 0, wartezeit_bis = NULL WHERE email = ?",
                passwortEncoder.encode(passwort), email);
    }

    private GastAnsicht gast(String email, Sprache sprache) {
        return alsAdmin(() -> gaeste.erfassen(
                new GastDaten("Muster", "Anna", email, Set.of(Rolle.HOCHZEIT), sprache)));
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
}
