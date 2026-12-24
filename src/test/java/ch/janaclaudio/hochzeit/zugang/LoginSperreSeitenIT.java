package ch.janaclaudio.hochzeit.zugang;

import static ch.janaclaudio.hochzeit.common.Browser.csrf;
import static ch.janaclaudio.hochzeit.common.Browser.ort;
import static org.assertj.core.api.Assertions.assertThat;

import ch.janaclaudio.hochzeit.common.Browser;
import ch.janaclaudio.hochzeit.common.Rolle;
import ch.janaclaudio.hochzeit.common.Sprache;
import ch.janaclaudio.hochzeit.gaeste.service.GaesteVerwaltung;
import ch.janaclaudio.hochzeit.gaeste.service.GastDaten;
import ch.janaclaudio.hochzeit.testbasis.MariaDbKontext;
import ch.janaclaudio.hochzeit.testbasis.Testdaten;
import ch.janaclaudio.hochzeit.testbasis.UhrKontext;
import ch.janaclaudio.hochzeit.testbasis.UhrKontext.StellbareUhr;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import java.util.regex.Pattern;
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
 * Login-Sperre nach Fehlversuchen ueber echtes HTTP unter {@code /produktion} (Story 3.4). Jeder Versuch
 * kommt aus einem neuen Browser ohne Cookies: Zaehler und Wartezeit haengen am Konto, nicht an der Session.
 */
@SpringBootTest(
        webEnvironment = WebEnvironment.RANDOM_PORT,
        properties = {
                "server.servlet.context-path=/produktion",
                Testdaten.ADMIN_EMAIL_PROPERTY,
                Testdaten.ADMIN_PASSWORT_PROPERTY})
@Import({MariaDbKontext.class, UhrKontext.class})
@ExtendWith(OutputCaptureExtension.class)
class LoginSperreSeitenIT {

    private static final String KONTEXT = "/produktion";
    private static final String EMAIL = "anna@x.ch";
    private static final String PASSWORT = "Sonnenblume-42";
    private static final String FALSCH = "Falsches-Passwort-9";
    private static final Duration FUENF_MINUTEN = Duration.ofMinutes(5);
    private static final String ALLGEMEIN = "E-Mail oder Passwort stimmt nicht.";
    private static final String WARTEZEIT = "Zu viele Versuche. Bitte wartet 5 Minuten und versucht es dann nochmals.";
    private static final String GESPERRT = "Euer Konto ist gesperrt. Bitte meldet euch bei uns.";

    @Value("${local.server.port}")
    private int port;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private GaesteVerwaltung gaeste;

    @Autowired
    private PasswordEncoder passwortEncoder;

    @Autowired
    private StellbareUhr uhr;

    private long haushalt;

    @BeforeEach
    void gastMitPasswort() {
        Testdaten.leereGaeste(jdbc);
        jdbc.update("UPDATE konto SET fehlversuche = 0, wartezeit_bis = NULL");
        haushalt = alsAdmin(() -> gaeste.erfassen(
                new GastDaten("Muster", "Anna", EMAIL, Set.of(Rolle.HOCHZEIT), Sprache.DE)).id());
        jdbc.update("UPDATE konto SET passwort_hash = ? WHERE email = ?", passwortEncoder.encode(PASSWORT), EMAIL);
    }

    @Test
    void wartezeitNachDemDrittenFehlversuch(CapturedOutput ausgabe) throws Exception {
        pruefeMeldung(EMAIL, FALSCH, ALLGEMEIN);
        pruefeMeldung(EMAIL, FALSCH, ALLGEMEIN);
        pruefeMeldung(EMAIL, FALSCH, WARTEZEIT);

        pruefeMeldung(EMAIL, PASSWORT, WARTEZEIT);
        pruefeMeldung(EMAIL, FALSCH, WARTEZEIT);
        assertThat(fehlversuche(EMAIL)).isEqualTo(3);

        uhr.vor(FUENF_MINUTEN);
        pruefeEingeloggt(EMAIL, PASSWORT, "/");
        assertThat(fehlversuche(EMAIL)).isZero();

        assertThat(ausgabe.getAll()).doesNotContainIgnoringCase(EMAIL).doesNotContain(PASSWORT, FALSCH);
    }

    @Test
    void sperreNachDemFuenftenBeendetSessionsUndReaktivierenHebtSieAuf() throws Exception {
        Browser eingeloggt = Browser.http(port, KONTEXT);
        assertThat(ort(login(eingeloggt, EMAIL, PASSWORT))).isEqualTo(KONTEXT + "/");
        assertThat(ort(eingeloggt.get("/gast"))).isEqualTo(KONTEXT + "/");

        dreiFehlversuche(EMAIL);
        assertThat(ort(eingeloggt.get("/gast"))).as("Wartezeit beendet keine Session").isEqualTo(KONTEXT + "/");
        uhr.vor(FUENF_MINUTEN);
        pruefeMeldung(EMAIL, FALSCH, ALLGEMEIN);
        pruefeMeldung(EMAIL, FALSCH, GESPERRT);

        HttpResponse<String> danach = eingeloggt.get("/gast");
        assertThat(danach.statusCode()).isEqualTo(302);
        assertThat(ort(danach)).endsWith(KONTEXT + "/login");
        uhr.vor(Duration.ofDays(1));
        pruefeMeldung(EMAIL, PASSWORT, GESPERRT);
        pruefeMeldung(EMAIL, FALSCH, GESPERRT);
        Browser admin = Browser.http(port, KONTEXT);
        login(admin, Testdaten.ADMIN_EMAIL, Testdaten.ADMIN_PASSWORT);
        assertThat(admin.get("/admin/gaeste").body()).contains("admin-chip--gesperrt\">Gesperrt</span>");

        alsAdmin(() -> gaeste.reaktivieren(haushalt));
        assertThat(fehlversuche(EMAIL)).isZero();
        pruefeEingeloggt(EMAIL, PASSWORT, "/");
    }

    @Test
    void reaktivierenHebtAuchDieWartezeitAuf() throws Exception {
        dreiFehlversuche(EMAIL);
        alsAdmin(() -> gaeste.sperren(haushalt));
        pruefeMeldung(EMAIL, PASSWORT, GESPERRT);
        pruefeMeldung(EMAIL, FALSCH, GESPERRT);

        alsAdmin(() -> gaeste.reaktivieren(haushalt));

        pruefeEingeloggt(EMAIL, PASSWORT, "/");
    }

    @Test
    void erfolgSetztDenZaehlerZurueck() throws Exception {
        pruefeMeldung(EMAIL, FALSCH, ALLGEMEIN);
        pruefeMeldung(EMAIL, FALSCH, ALLGEMEIN);
        assertThat(fehlversuche(EMAIL)).isEqualTo(2);
        pruefeEingeloggt(EMAIL, PASSWORT, "/");
        assertThat(fehlversuche(EMAIL)).isZero();
        pruefeMeldung(EMAIL, FALSCH, ALLGEMEIN);
    }

    @Test
    void adminKontoWirdNieGesperrt() throws Exception {
        dreiFehlversuche(Testdaten.ADMIN_EMAIL);
        for (int versuch = 4; versuch <= 7; versuch++) {
            uhr.vor(FUENF_MINUTEN);
            pruefeMeldung(Testdaten.ADMIN_EMAIL, FALSCH, WARTEZEIT);
            pruefeMeldung(Testdaten.ADMIN_EMAIL, Testdaten.ADMIN_PASSWORT, WARTEZEIT);
            assertThat(fehlversuche(Testdaten.ADMIN_EMAIL)).isEqualTo(versuch);
        }
        uhr.vor(FUENF_MINUTEN);
        pruefeEingeloggt(Testdaten.ADMIN_EMAIL, Testdaten.ADMIN_PASSWORT, "/admin");
        assertThat(fehlversuche(Testdaten.ADMIN_EMAIL)).isZero();
    }

    @Test
    void unbekannteAdresseUndKontoOhnePasswortBleibenAllgemein() throws Exception {
        jdbc.update("UPDATE konto SET passwort_hash = NULL WHERE email = ?", EMAIL);
        for (int i = 0; i < 6; i++) {
            pruefeMeldung("niemand@x.ch", FALSCH, ALLGEMEIN);
            pruefeMeldung(EMAIL, FALSCH, ALLGEMEIN);
        }
        assertThat(fehlversuche(EMAIL)).isZero();
    }

    @Test
    void meldungenInVierSprachenUndNurEineGleichzeitig() throws Exception {
        Browser browser = Browser.http(port, KONTEXT);
        assertThat(browser.get("/login?wartezeit&lang=fr").body())
                .contains("Trop de tentatives. Veuillez attendre 5 minutes, puis réessayer.");
        assertThat(browser.get("/login?wartezeit&lang=it").body())
                .contains("Troppi tentativi. Aspettate 5 minuti e poi riprovate.");
        assertThat(browser.get("/login?wartezeit&lang=en").body())
                .contains("Too many attempts. Please wait 5 minutes and then try again.");
        assertThat(browser.get("/login?gesperrt&lang=en").body())
                .contains("Your account is locked. Please get in touch with us.");

        assertThat(browser.get("/login?fehler&wartezeit&gesperrt&abgemeldet&abgelaufen&lang=de").body())
                .contains(GESPERRT)
                .doesNotContain(WARTEZEIT, ALLGEMEIN, "role=\"status\"");
        assertThat(browser.get("/login?fehler&wartezeit&abgemeldet").body())
                .contains(WARTEZEIT)
                .doesNotContain(ALLGEMEIN, "role=\"status\"");
    }

    // ----------------------------------------------------------------- Hilfen

    private void dreiFehlversuche(String email) throws Exception {
        pruefeMeldung(email, FALSCH, ALLGEMEIN);
        pruefeMeldung(email, FALSCH, ALLGEMEIN);
        pruefeMeldung(email, FALSCH, WARTEZEIT);
    }

    /** Login aus einem neuen Browser scheitert mit genau dieser Meldung am weiterhin sichtbaren Formular. */
    private void pruefeMeldung(String email, String passwort, String meldung) throws Exception {
        Browser browser = Browser.http(port, KONTEXT);
        HttpResponse<String> antwort = login(browser, email, passwort);
        assertThat(antwort.statusCode()).isEqualTo(302);
        assertThat(ort(antwort)).startsWith(KONTEXT + "/login?");
        String seite = browser.get(ort(antwort).substring(KONTEXT.length())).body();
        assertThat(seite)
                .containsPattern("id=\"login-fehler\" class=\"gast-formular__fehler\" role=\"alert\">"
                        + Pattern.quote(meldung) + "</p>")
                .contains("aria-describedby=\"login-fehler\"", "name=\"email\"", "name=\"passwort\"")
                .doesNotContain(email, "??");
        assertThat(seite.contains("aria-invalid=\"true\"")).as("Felder nur beim allgemeinen Fehler ungueltig")
                .isEqualTo(ALLGEMEIN.equals(meldung));
        assertThat(ort(browser.get("/gast"))).as("nicht eingeloggt").endsWith(KONTEXT + "/login");
    }

    private void pruefeEingeloggt(String email, String passwort, String ziel) throws Exception {
        Browser browser = Browser.http(port, KONTEXT);
        assertThat(ort(login(browser, email, passwort))).isEqualTo(KONTEXT + ziel);
        assertThat(browser.get(ziel).body()).as("eingeloggt").contains("action=\"/produktion/logout\"");
    }

    private static HttpResponse<String> login(Browser browser, String email, String passwort) throws Exception {
        return browser.post("/login",
                Map.of("email", email, "passwort", passwort, "_csrf", csrf(browser.get("/login"))));
    }

    private int fehlversuche(String email) {
        return jdbc.queryForObject("SELECT fehlversuche FROM konto WHERE email = ?", Integer.class, email);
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
