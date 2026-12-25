package ch.janaclaudio.hochzeit.inhalte;

import static ch.janaclaudio.hochzeit.common.Browser.csrf;
import static ch.janaclaudio.hochzeit.common.Browser.ort;
import static org.assertj.core.api.Assertions.assertThat;

import ch.janaclaudio.hochzeit.common.Browser;
import ch.janaclaudio.hochzeit.common.Rolle;
import ch.janaclaudio.hochzeit.common.Sprache;
import ch.janaclaudio.hochzeit.gaeste.service.GaesteVerwaltung;
import ch.janaclaudio.hochzeit.gaeste.service.GastDaten;
import ch.janaclaudio.hochzeit.rueckmeldung.service.AnmeldeschlussVerwaltung;
import ch.janaclaudio.hochzeit.testbasis.MariaDbKontext;
import ch.janaclaudio.hochzeit.testbasis.Testdaten;
import java.net.URI;
import java.net.http.HttpResponse;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;

/** Sektion „Rueckmeldung“ der Startseite und ihr Formular ueber echtes HTTP unter {@code /produktion} (Story 5.2). */
@SpringBootTest(
        webEnvironment = WebEnvironment.RANDOM_PORT,
        properties = {
                "server.servlet.context-path=/produktion",
                Testdaten.ADMIN_EMAIL_PROPERTY,
                Testdaten.ADMIN_PASSWORT_PROPERTY})
@Import(MariaDbKontext.class)
class RueckmeldungSeitenIT {

    private static final String KONTEXT = "/produktion";
    private static final String PFAD = "/gast/rueckmeldung";
    private static final String SEKTION = KONTEXT + "/#rueckmeldung";
    private static final String EMAIL = "anna@x.ch";
    private static final String PASSWORT = "Sonnenblume-42";
    private static final String DANKE = "Danke! Eure Antwort ist gespeichert.";
    private static final String KONFLIKT = "Eure Antwort wurde inzwischen geändert.";
    private static final Pattern STATUS = Pattern.compile(
            "<fieldset class=\"([^\"]+)\".*?<legend[^>]*>([^<]+)</legend>.*?-status\">([^<]+)</p>", Pattern.DOTALL);

    @Value("${local.server.port}")
    private int port;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private GaesteVerwaltung gaeste;

    @Autowired
    private PasswordEncoder passwortEncoder;

    @Autowired
    private AnmeldeschlussVerwaltung anmeldeschluss;

    private Browser browser;

    @BeforeEach
    @AfterEach
    void leer() {
        Testdaten.leereGaeste(jdbc);
        Testdaten.ohneAnmeldeschluss(jdbc);
        browser = Browser.http(port, KONTEXT);
    }

    @Test
    void ohneAntwortLeeresFormularNurMitEigenenAnlaessen() throws Exception {
        gastAngemeldet(Rolle.APERO, Rolle.HOCHZEIT);
        String sektion = sektion();
        assertThat(status(sektion)).containsExactly(
                "gast-antwort Apéro: Noch keine Antwort", "gast-antwort Hochzeit: Noch keine Antwort");
        assertThat(sektion)
                .contains(">Antwort senden</button>", "<option value=\"\">Bitte wählen</option>",
                        "Seid ihr dabei? Ihr könnt eure Antwort jederzeit ändern.")
                .doesNotContain("checked", "selected", "aria-invalid", "gast-meldung", "gast-formular__fehler", "??");
        assertThat(Pattern.compile("<option value=\"([^\"]*)\"").matcher(sektion).results().map(t -> t.group(1)))
                .containsExactly("", "1", "2", "3", "4", "5", "6", "7", "8", "9", "10");
        assertThat(browser.get("/").body()).doesNotContain("Ferien", "FERIEN", "ferien");
        for (String anlass : List.of("apero", "hochzeit")) {
            assertThat(sektion(browser.get("/"), anlass)).contains("href=\"#rueckmeldung\">Jetzt antworten</a>");
        }
    }

    @Test
    void antwortenUndAendern() throws Exception {
        gastAngemeldet(Rolle.APERO, Rolle.HOCHZEIT);

        HttpResponse<String> antwort = sende("ja", "nein", "2", "<b>Nüsse</b>\r\n");
        assertThat(antwort.statusCode()).isEqualTo(302);
        assertThat(ort(antwort)).isEqualTo(SEKTION);
        String sektion = sektion();
        assertThat(status(sektion)).containsExactly(
                "gast-antwort gast-antwort--ja Apéro: Zugesagt", "gast-antwort gast-antwort--nein Hochzeit: Abgesagt");
        assertThat(sektion)
                .contains(DANKE, ">Antwort ändern</button>", "&lt;b&gt;Nüsse&lt;/b&gt;</textarea>")
                .contains("name=\"antworten[APERO]\" value=\"ja\" checked", "name=\"antworten[HOCHZEIT]\" value=\"nein\" checked")
                .contains("<option value=\"2\" selected=\"selected\">2</option>")
                .doesNotContain("<b>");
        assertThat(sektion()).as("Meldung nur einmal").doesNotContain(DANKE).contains(">Antwort ändern</button>");

        sende("nein", "nein", "2", "");
        assertThat(sektion()).contains(DANKE).doesNotContain("selected");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM rueckmeldung WHERE personen IS NULL AND bemerkung IS NULL",
                Integer.class)).isOne();
    }

    @Test
    void fehlerStehenAmFeldUndEingabenBleiben() throws Exception {
        gastAngemeldet(Rolle.APERO, Rolle.HOCHZEIT);
        for (String personen : List.of("0", "11", "", "abc", "99999999999")) {
            assertThat(ort(sende("ja", "nein", personen, "Text bleibt"))).isEqualTo(SEKTION);
            assertThat(sektion()).as(personen)
                    .contains("id=\"personen-fehler\"", "aria-describedby=\"personen-fehler\"", "Text bleibt</textarea>",
                            "value=\"ja\" checked", "Eure Angaben sind noch nicht gespeichert.",
                            ">Antwort senden</button>")
                    .doesNotContain("antwort-apero-fehler", "bemerkung-fehler", DANKE, "??");
        }
        String zuLang = "x".repeat(501);
        sende(null, "ja", "3", zuLang);
        assertThat(sektion())
                .contains("id=\"antwort-apero-fehler\">Bitte wählt „Ja, gerne“ oder „Leider nicht“.</p>",
                        "aria-describedby=\"antwort-apero-status antwort-apero-fehler\"")
                .contains("id=\"bemerkung-fehler\"", zuLang + "</textarea>", "<option value=\"3\" selected")
                .doesNotContain("antwort-hochzeit-fehler", "personen-fehler");
        assertThat(anzahl()).isZero();
        assertThat(sektion()).as("nur einmal").doesNotContain("fehler");
    }

    @Test
    void zweiBrowserUeberschreibenNichts() throws Exception {
        gastAngemeldet(Rolle.APERO, Rolle.HOCHZEIT);
        Browser zweiter = Browser.http(port, KONTEXT);
        Browser erster = browser;
        browser = zweiter;
        anmelden(EMAIL, PASSWORT);
        Map<String, String> veraltet = formular("nein", "nein", "", "zweiter");
        browser = erster;
        sende("ja", "ja", "4", "erster");

        assertThat(ort(zweiter.post(PFAD, veraltet))).isEqualTo(SEKTION);
        browser = zweiter;
        assertThat(sektion()).contains(KONFLIKT, "erster</textarea>", "<option value=\"4\" selected")
                .doesNotContain("zweiter", DANKE);
        // Erst jetzt, mit dem gesehenen Stand, laesst sich die Antwort ersetzen.
        sende("nein", "nein", "", "zweiter");
        assertThat(sektion()).contains(DANKE, "zweiter</textarea>");

        Map<String, String> kaputt = formular("ja", "ja", "4", "x");
        kaputt.put("version", "abc");
        browser.post(PFAD, kaputt);
        assertThat(sektion()).contains(KONFLIKT, "zweiter</textarea>");
    }

    /** Nach einem Fehler bleibt die Version der gesehenen Seite: Der naechste Versuch ueberschreibt nichts Ungesehenes. */
    @Test
    void nachEinemFehlerBleibtDieAlteVersion() throws Exception {
        gastAngemeldet(Rolle.APERO, Rolle.HOCHZEIT);
        sende("ja", "ja", "4", "");
        Map<String, String> fehlerhaft = formular("ja", "ja", "", "");
        jdbc.update("UPDATE rueckmeldung SET personen = 5, version = version + 1");
        browser.post(PFAD, fehlerhaft);
        sende("ja", "ja", "6", "");
        assertThat(sektion()).contains(KONFLIKT, "<option value=\"5\" selected");
    }

    @Test
    void doppeltGesendetIstWieErfolg() throws Exception {
        gastAngemeldet(Rolle.APERO, Rolle.HOCHZEIT);
        Map<String, String> formular = formular("ja", "nein", "2", "");
        browser.post(PFAD, formular);
        browser.post(PFAD, formular);
        assertThat(sektion()).contains(DANKE);
        assertThat(jdbc.queryForObject("SELECT version FROM rueckmeldung", Long.class)).isZero();
    }

    @Test
    void fremderAnlassImPostWirdNichtGespeichert() throws Exception {
        gastAngemeldet(Rolle.APERO, Rolle.HOCHZEIT);
        Map<String, String> formular = formular("nein", "nein", "2", "");
        formular.put("antworten[FERIEN]", "ja");
        formular.put("antworten[QUATSCH]", "ja");
        formular.put("kontoId", "1");
        browser.post(PFAD, formular);
        assertThat(sektion()).contains(DANKE);
        assertThat(jdbc.queryForList("SELECT anlass FROM rueckmeldung_antwort", String.class))
                .containsExactlyInAnyOrder("APERO", "HOCHZEIT");
        assertThat(jdbc.queryForObject("SELECT personen FROM rueckmeldung", Integer.class)).isNull();
    }

    @Test
    void neueRolleZeigtOffenenAnlass() throws Exception {
        gastAngemeldet(Rolle.APERO, Rolle.HOCHZEIT);
        sende("ja", "nein", "2", "");
        jdbc.update("INSERT INTO konto_rolle (konto_id, rolle) SELECT id, 'FERIEN' FROM konto WHERE email = ?", EMAIL);
        browser = Browser.http(port, KONTEXT);
        anmelden(EMAIL, PASSWORT);
        assertThat(status(sektion())).containsExactly("gast-antwort gast-antwort--ja Apéro: Zugesagt",
                "gast-antwort gast-antwort--nein Hochzeit: Abgesagt", "gast-antwort Ferien: Noch keine Antwort");
    }

    @Test
    void nurWunschlisteKeineSektionUnd403() throws Exception {
        gastAngemeldet(Rolle.WUNSCHLISTE);
        HttpResponse<String> seite = browser.get("/");
        assertThat(seite.body()).doesNotContain("rueckmeldung", "Rückmeldung", "Jetzt antworten");
        assertThat(browser.get(PFAD).statusCode()).isEqualTo(403);
        assertThat(browser.post(PFAD, Map.of("_csrf", csrf(seite), "antworten[APERO]", "nein")).statusCode())
                .isEqualTo(403);
        assertThat(anzahl()).isZero();
    }

    @Test
    void ohneCsrfWirdNichtsGespeichert() throws Exception {
        gastAngemeldet(Rolle.APERO, Rolle.HOCHZEIT);
        Map<String, String> formular = formular("ja", "ja", "2", "");
        formular.remove("_csrf");
        assertThat(browser.post(PFAD, formular).statusCode()).isEqualTo(403);
        assertThat(anzahl()).isZero();
    }

    /** Die Session ist beim Senden abgelaufen: Nach dem Login geht es zurueck zur Sektion. */
    @Test
    void abgelaufeneSessionFuehrtNachDemLoginZurSektion() throws Exception {
        gastAngemeldet(Rolle.APERO, Rolle.HOCHZEIT);
        Map<String, String> formular = formular("ja", "ja", "2", "");
        browser.setzeCookie("JSESSIONID", "abgelaufen");
        HttpResponse<String> antwort = browser.post(PFAD, formular,
                "Referer", "http://127.0.0.1:" + port + KONTEXT + "/");
        assertThat(ort(antwort)).isEqualTo(KONTEXT + "/login?abgelaufen");
        assertThat(anzahl()).isZero();

        assertThat(URI.create(ort(anmelden(EMAIL, PASSWORT))).getPath()).isEqualTo(KONTEXT + PFAD);
        assertThat(ort(browser.get(PFAD))).isEqualTo(SEKTION);
    }

    @Test
    void adminAntwortetZuAllenAnlaessen() throws Exception {
        anmelden(Testdaten.ADMIN_EMAIL, Testdaten.ADMIN_PASSWORT);
        Map<String, String> formular = formular("ja", "ja", "1", "");
        browser.post(PFAD, formular);
        assertThat(sektion()).contains("id=\"antwort-ferien-fehler\"");
        formular.put("antworten[FERIEN]", "ja");
        browser.post(PFAD, formular);
        assertThat(sektion()).contains(DANKE);
        assertThat(jdbc.queryForObject("SELECT k.email FROM rueckmeldung r JOIN konto k ON k.id = r.konto_id",
                String.class)).isEqualTo(Testdaten.ADMIN_EMAIL);
    }

    @Test
    void hinweisMitAnmeldeschlussNurBisDahin() throws Exception {
        gastAngemeldet(Rolle.APERO, Rolle.HOCHZEIT);
        setzeAnmeldeschluss(LocalDate.of(2027, 8, 7));
        assertThat(sektion()).contains("Bitte antwortet bis Samstag, 7. August 2027.");
        assertThat(sektion("/?lang=fr")).contains("Merci de répondre jusqu’au samedi 7 août 2027.");
        assertThat(sektion("/?lang=it")).contains("Rispondete per favore entro sabato 7 agosto 2027.");
        assertThat(sektion("/?lang=en")).contains("Please reply by Saturday 7 August 2027.");

        // Nach dem Anmeldeschluss: noch keine Sperre (Story 5.3).
        Testdaten.ohneAnmeldeschluss(jdbc);
        setzeAnmeldeschluss(LocalDate.of(2026, 8, 7));
        assertThat(sektion("/?lang=de")).contains("Seid ihr dabei? Ihr könnt").doesNotContain("2026");
        sende("ja", "nein", "2", "");
        assertThat(sektion()).contains(DANKE);
    }

    @Test
    void texteInAllenVierSprachen() throws Exception {
        gastAngemeldet(Rolle.APERO, Rolle.HOCHZEIT);
        pruefeTexte("de", "Rückmeldung", "Noch keine Antwort", "Antwort senden", "Zugesagt", "Abgesagt",
                "Antwort ändern", "Danke! Eure Antwort ist gespeichert.", "Jetzt antworten");
        pruefeTexte("fr", "Réponse", "Pas encore de réponse", "Envoyer la réponse", "Accepté", "Décliné",
                "Modifier la réponse", "Merci\u00a0! Votre réponse est enregistrée.", "Répondre maintenant");
        pruefeTexte("it", "Risposta", "Ancora nessuna risposta", "Inviare la risposta", "Accettato", "Declinato",
                "Modificare la risposta", "Grazie! La vostra risposta è salvata.", "Rispondere ora");
        pruefeTexte("en", "RSVP", "No reply yet", "Send reply", "Accepted", "Declined",
                "Change reply", "Thank you! Your reply has been saved.", "Reply now");
    }

    private void pruefeTexte(String sprache, String titel, String offen, String senden, String zugesagt,
            String abgesagt, String aendern, String danke, String jetztAntworten) throws Exception {
        jdbc.update("DELETE FROM rueckmeldung_antwort");
        jdbc.update("DELETE FROM rueckmeldung");
        assertThat(sektion("/?lang=" + sprache)).as(sprache)
                .contains("id=\"rueckmeldung-titel\">" + titel + "</h2>", ">" + offen + "</p>", ">" + senden + "</button>");
        assertThat(browser.get("/").body()).as(sprache)
                .contains("href=\"#rueckmeldung\">" + titel + "</a>", "href=\"#rueckmeldung\">" + jetztAntworten + "</a>")
                .doesNotContain("??");
        sende(null, "ja", "", "x".repeat(501));
        assertThat(sektion()).as(sprache).contains("antwort-apero-fehler", "personen-fehler", "bemerkung-fehler")
                .doesNotContain("??");
        sende("ja", "nein", "2", "");
        assertThat(sektion()).as(sprache).contains(danke, ">" + zugesagt + "</p>", ">" + abgesagt + "</p>",
                ">" + aendern + "</button>");
    }

    // ----------------------------------------------------------------- Hilfen

    /** Felder wie im Browser: Version und CSRF-Token aus der aktuellen Seite. */
    private Map<String, String> formular(String apero, String hochzeit, String personen, String bemerkung)
            throws Exception {
        HttpResponse<String> seite = browser.get("/");
        Matcher version = Pattern.compile("name=\"version\"(?: value=\"(\\d+)\")?").matcher(seite.body());
        assertThat(version.find()).isTrue();
        Map<String, String> felder = new HashMap<>();
        felder.put("_csrf", csrf(seite));
        felder.put("version", version.group(1) == null ? "" : version.group(1));
        if (apero != null) {
            felder.put("antworten[APERO]", apero);
        }
        if (hochzeit != null) {
            felder.put("antworten[HOCHZEIT]", hochzeit);
        }
        felder.put("personen", personen);
        felder.put("bemerkung", bemerkung);
        return felder;
    }

    private HttpResponse<String> sende(String apero, String hochzeit, String personen, String bemerkung)
            throws Exception {
        return browser.post(PFAD, formular(apero, hochzeit, personen, bemerkung));
    }

    private String sektion() throws Exception {
        return sektion("/");
    }

    private String sektion(String pfad) throws Exception {
        return sektion(browser.get(pfad), "rueckmeldung");
    }

    private static String sektion(HttpResponse<String> seite, String anker) {
        Matcher m = Pattern.compile("<section[^>]* id=\"" + anker + "\".*?</section>", Pattern.DOTALL)
                .matcher(seite.body());
        assertThat(m.find()).as("Sektion " + anker).isTrue();
        return m.group();
    }

    /** {@code klassen Anlass: Status} je Zeile. */
    private static List<String> status(String sektion) {
        return STATUS.matcher(sektion).results().map(t -> t.group(1) + " " + t.group(2) + ": " + t.group(3)).toList();
    }

    private int anzahl() {
        return jdbc.queryForObject("SELECT COUNT(*) FROM rueckmeldung", Integer.class);
    }

    private void gastAngemeldet(Rolle... rollen) throws Exception {
        alsAdmin(() -> gaeste.erfassen(new GastDaten("Muster", "Anna", EMAIL, Set.of(rollen), Sprache.DE)));
        jdbc.update("UPDATE konto SET passwort_hash = ? WHERE email = ?", passwortEncoder.encode(PASSWORT), EMAIL);
        anmelden(EMAIL, PASSWORT);
    }

    private HttpResponse<String> anmelden(String email, String passwort) throws Exception {
        HttpResponse<String> login = browser.post("/login", Map.of(
                "email", email, "passwort", passwort, "_csrf", csrf(browser.get("/login"))));
        assertThat(ort(login)).doesNotContain("fehler");
        return login;
    }

    private void setzeAnmeldeschluss(LocalDate tag) {
        alsAdmin(() -> anmeldeschluss.setzen(tag, 0, true));
    }

    private static void alsAdmin(Runnable aktion) {
        SecurityContextHolder.getContext().setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                Testdaten.ADMIN_EMAIL, null, AuthorityUtils.createAuthorityList("ROLE_ADMINISTRATOR")));
        try {
            aktion.run();
        } finally {
            SecurityContextHolder.clearContext();
        }
    }
}
