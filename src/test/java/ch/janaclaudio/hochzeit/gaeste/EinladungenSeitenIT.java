package ch.janaclaudio.hochzeit.gaeste;

import static ch.janaclaudio.hochzeit.common.Browser.csrf;
import static ch.janaclaudio.hochzeit.common.Browser.ort;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;

import ch.janaclaudio.hochzeit.common.Browser;
import ch.janaclaudio.hochzeit.common.Rolle;
import ch.janaclaudio.hochzeit.common.Sprache;
import ch.janaclaudio.hochzeit.gaeste.service.GaesteVerwaltung;
import ch.janaclaudio.hochzeit.gaeste.service.GastDaten;
import ch.janaclaudio.hochzeit.testbasis.Mailpit;
import ch.janaclaudio.hochzeit.testbasis.MailpitKontext;
import ch.janaclaudio.hochzeit.testbasis.MariaDbKontext;
import ch.janaclaudio.hochzeit.testbasis.Testdaten;
import ch.janaclaudio.hochzeit.testbasis.UhrKontext;
import ch.janaclaudio.hochzeit.testbasis.UhrKontext.StellbareUhr;
import ch.janaclaudio.hochzeit.versand.service.Versand;
import jakarta.mail.Message;
import jakarta.mail.internet.MimeMessage;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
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
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * „Einladungen senden“ ueber echtes HTTP unter {@code /produktion} mit Mailpit und stellbarer Uhr (Story 3.6):
 * Vorschau, Testmail, Bestaetigung, Start, Fortschritt als Seite und JSON, Hinweis auf der Uebersicht. Etappen
 * zu 50, Pause 1 Minute, Tageskontingent 500 (Vorgaben); der Scheduler laeuft nur von Hand.
 */
@SpringBootTest(
        webEnvironment = WebEnvironment.RANDOM_PORT,
        properties = {
                "server.servlet.context-path=/produktion",
                Testdaten.ADMIN_EMAIL_PROPERTY,
                Testdaten.ADMIN_PASSWORT_PROPERTY,
                "app.basis-url=https://hochzeit.example",
                "app.mail.absender=hochzeit@example.ch",
                "app.versand.intervall=PT1H"})
@Import({MariaDbKontext.class, MailpitKontext.class, UhrKontext.class})
@ExtendWith(OutputCaptureExtension.class)
// Fuer die direkten Aufrufe von GaesteVerwaltung; die HTTP-Anfragen melden sich selbst an.
@WithMockUser(roles = "ADMINISTRATOR")
class EinladungenSeitenIT {

    private static final String KONTEXT = "/produktion";
    private static final String VORSCHAU = "/admin/gaeste/einladungen";
    private static final String SENDEN = VORSCHAU + "/senden";
    private static final String FORTSCHRITT = "/admin/versand";
    private static final String API = "/api/versand/fortschritt";
    private static final String GATE_WARNUNG = "Das Vorschau-Passwort ist noch aktiv";
    private static final Instant MORGEN = Instant.parse("2027-02-01T09:00:00Z");
    private static final Pattern STAND = Pattern.compile("senden\\?stand=([0-9a-f]{64})\"");

    @Value("${local.server.port}")
    private int port;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private GaesteVerwaltung gaeste;

    @Autowired
    private Versand versand;

    @Autowired
    private Mailpit mailpit;

    @Autowired
    private StellbareUhr uhr;

    @Autowired
    private PasswordEncoder passwortEncoder;

    @MockitoSpyBean
    private JavaMailSender smtp;

    private Browser admin;

    @BeforeEach
    void anmelden() throws Exception {
        Testdaten.leereGaeste(jdbc);
        mailpit.leeren();
        uhr.stelle(MORGEN);
        admin = angemeldet(Testdaten.ADMIN_EMAIL, Testdaten.ADMIN_PASSWORT);
    }

    // ---------------------------------------------------------------------- Vorschau

    @Test
    void vorschauZeigtZahlenUndMailJeSprache() throws Exception {
        gaeste(66, Sprache.DE);
        gast("claire@example.fr", "Claire", Sprache.FR);
        gast("marco@example.it", "Marco", Sprache.IT);
        gast("emma@example.uk", "Emma", Sprache.EN);
        gast("liam@example.uk", "Liam", Sprache.EN);

        assertThat(admin.get("/admin/gaeste").body())
                .contains("href=\"/produktion/admin/gaeste/einladungen\">Einladungen senden</a>");
        String seite = admin.get(VORSCHAU).body();
        assertThat(text(seite))
                .contains("70 Empfänger", "2 Etappen à 50", "≈ 3 Minuten Dauer", "DE (66) FR (1) IT (1) EN (2)")
                .contains("Von Jana &amp; Claudio &lt;hochzeit@example.ch&gt;")
                .contains("Betreff Wir heiraten – eure persönliche Einladung")
                .contains("Liebe/r Gast1", "Einladung öffnen", "14 Tage gültig", "Testmail an mich")
                .contains("70 Einladungen senden")
                .doesNotContain("??", GATE_WARNUNG, "Tageskontingent", "gesperrt");
        assertThat(seite).contains("<span class=\"admin-mail__knopf\">Einladung öffnen</span>")
                .doesNotContain("/link/", "disabled");

        assertThat(text(admin.get(VORSCHAU + "?sprache=fr").body())).contains("Chère/Cher Claire", "Ouvrir l’invitation");
        assertThat(text(admin.get(VORSCHAU + "?sprache=it").body())).contains("Cara/Caro Marco", "Apri l’invito");
        assertThat(text(admin.get(VORSCHAU + "?sprache=en").body())).contains("Dear Emma", "Open invitation");
        assertThat(text(admin.get(VORSCHAU + "?sprache=xx").body())).contains("Liebe/r Gast1");
    }

    @Test
    void einEmpfaengerInDerEinzahl() throws Exception {
        gast("anna@x.ch", "Anna", Sprache.FR);

        String seite = text(admin.get(VORSCHAU).body());
        assertThat(seite).contains("1 Empfänger 1 Etappe ≈ 1 Minute Dauer", "1 Einladung senden", "Chère/Cher Anna");

        String bestaetigung = text(bestaetigung().body());
        assertThat(bestaetigung).contains("1 Einladung senden?", "1 Gast bekommt eine Mail");
        // Sprache ohne Empfaenger: Beispielname vom ersten Empfaenger.
        assertThat(text(admin.get(VORSCHAU + "?sprache=en").body())).contains("EN (0)", "Dear Anna");
    }

    @Test
    void ohneEmpfaengerIstDerKnopfDeaktiviert() throws Exception {
        long id = gast("anna@x.ch", "Anna", Sprache.DE);
        gaeste.neuenLinkSenden(id);

        String seite = admin.get(VORSCHAU).body();
        assertThat(text(seite)).contains("Alle Gäste sind bereits eingeladen.").doesNotContain("gesperrt", "Mailvorschau");
        assertThat(seite).containsPattern("<button[^>]*disabled").doesNotContain("senden?stand=");

        gaeste.sperren(gast("a@x.ch", "A", Sprache.DE));
        gaeste.sperren(gast("b@x.ch", "B", Sprache.DE));
        assertThat(text(admin.get(VORSCHAU).body()))
                .contains("Alle Gäste sind bereits eingeladen.", "2 gesperrte Gäste sind nicht dabei");
        assertThat(text(admin.get("/admin/gaeste").body())).as("Filter zaehlt Gesperrte mit").contains("Nicht eingeladen 2");

        // Direkter Start und Testmail ohne Empfaenger.
        admin.post(SENDEN, Map.of("_csrf", token(), "stand", "x"));
        assertThat(text(admin.get(VORSCHAU).body())).contains("Die Empfänger haben sich seit der Vorschau geändert.");
        admin.post(VORSCHAU + "/testmail", Map.of("_csrf", token()));
        assertThat(admin.get(VORSCHAU).body()).contains("role=\"alert\"");
        assertThat(anzahl("mail_lauf")).isZero();
        assertThat(anzahl("mail_auftrag")).isEqualTo(1);
    }

    @Test
    void vorschauNenntFolgetageWennDasKontingentNichtReicht() throws Exception {
        gast("anna@x.ch", "Anna", Sprache.DE);
        verbraucheKontingent(500);
        assertThat(text(admin.get(VORSCHAU).body()))
                .contains("Das Tageskontingent von 500 Mails reicht heute nicht für alle. Der Rest geht an den Folgetagen hinaus.");
    }

    // ---------------------------------------------------------------------- Testmail

    @Test
    void testmailGehtAnDenAdminOhneEchtenLink(CapturedOutput ausgabe) throws Exception {
        gast("anna@x.ch", "Anna", Sprache.DE);
        gast("claire@example.fr", "Claire", Sprache.FR);

        HttpResponse<String> antwort = admin.post(VORSCHAU + "/testmail", Map.of("_csrf", token(), "sprache", "fr"));

        assertThat(antwort.statusCode()).isEqualTo(302);
        assertThat(ort(antwort)).isEqualTo(KONTEXT + VORSCHAU + "?sprache=fr");
        assertThat(text(admin.get(VORSCHAU + "?sprache=fr").body()))
                .contains("Testmail an admin@example.ch gesendet.", "Chère/Cher Claire");
        List<JsonNode> mails = mailpit.warteAuf(1);
        assertThat(mails).hasSize(1);
        JsonNode mail = mailpit.nachricht(mails.getFirst().path("ID").asString());
        assertThat(mail.path("To").get(0).path("Address").asString()).isEqualTo(Testdaten.ADMIN_EMAIL);
        assertThat(mail.path("Subject").asString()).isEqualTo("Nous nous marions – votre invitation personnelle");
        assertThat(mail.path("HTML").asString()).contains("Chère/Cher Claire")
                .contains("href=\"https://hochzeit.example/produktion/\"").doesNotContain("/link/");
        assertThat(anzahl("magic_link")).isZero();
        assertThat(jdbc.queryForMap("SELECT typ, prioritaet, status, empfaenger, anrede FROM mail_auftrag"))
                .containsEntry("typ", "TESTMAIL").containsEntry("prioritaet", "EINZEL").containsEntry("status", "GESENDET")
                .containsEntry("empfaenger", null).containsEntry("anrede", null);
        assertThat(ausgabe.getAll()).doesNotContain(Testdaten.ADMIN_EMAIL, "Claire");
    }

    @Test
    void testmailFehlerBleibtAufDerVorschau() throws Exception {
        gast("anna@x.ch", "Anna", Sprache.DE);
        doThrow(new MailSendException("refused")).when(smtp).send(any(MimeMessage.class));

        assertThat(ort(admin.post(VORSCHAU + "/testmail", Map.of("_csrf", token(), "sprache", "de"))))
                .isEqualTo(KONTEXT + VORSCHAU + "?sprache=de");

        String seite = admin.get(VORSCHAU + "?sprache=de").body();
        assertThat(seite).contains("role=\"alert\"");
        assertThat(text(seite)).contains("konnte nicht gesendet werden", "1 Einladung senden");
        assertThat(jdbc.queryForMap("SELECT typ, status, empfaenger, anrede FROM mail_auftrag"))
                .containsEntry("typ", "TESTMAIL").containsEntry("status", "FEHLGESCHLAGEN")
                .containsEntry("empfaenger", null).containsEntry("anrede", null);
    }

    // --------------------------------------------------------- Bestaetigung und Lauf

    @Test
    void ganzerLaufVonDerBestaetigungBisFertig(CapturedOutput ausgabe) throws Exception {
        gaeste(69, Sprache.DE);
        gast("kaputt@x.ch", "Karl", Sprache.DE);
        doAnswer(aufruf -> {
            MimeMessage mail = aufruf.getArgument(0);
            if (mail.getRecipients(Message.RecipientType.TO)[0].toString().startsWith("kaputt")) {
                throw new MailSendException("abgelehnt");
            }
            return aufruf.callRealMethod();
        }).when(smtp).send(any(MimeMessage.class));

        assertThat(text(admin.get(FORTSCHRITT).body())).contains("Noch kein Versand gestartet.");
        HttpResponse<String> bestaetigung = bestaetigung();
        assertThat(text(bestaetigung.body())).contains("70 Einladungen senden?").doesNotContain(GATE_WARNUNG, "??");
        assertThat(bestaetigung.body()).containsPattern("<a[^>]*autofocus[^>]*>Abbrechen</a>");
        assertThat(anzahl("mail_auftrag")).as("noch nichts gestartet").isZero();

        HttpResponse<String> start = admin.post(SENDEN, formular(bestaetigung));
        assertThat(start.statusCode()).isEqualTo(302);
        assertThat(ort(start)).isEqualTo(KONTEXT + FORTSCHRITT);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM mail_auftrag WHERE prioritaet = 'MASSE'", Long.class))
                .isEqualTo(70);

        String seite = admin.get(FORTSCHRITT).body();
        assertThat(text(seite)).contains("Versand der Einladungen", "Etappe 1 von 2", "0 von 70 gesendet",
                "Du kannst die Seite schliessen, der Versand läuft weiter.").doesNotContain("??");
        assertThat(seite)
                .contains("data-url=\"/produktion/api/versand/fortschritt\"", "data-laeuft=\"true\"")
                .containsPattern("<progress[^>]*value=\"0\"[^>]*max=\"70\"")
                .containsPattern("<script src=\"/produktion/js/versand-fortschritt[^\"]*\\.js\"")
                .contains("aria-live=\"polite\"");
        // Alles, was js/versand-fortschritt.js auf der Seite sucht (data-rest nur in der Pause, siehe unten).
        long lauf = jdbc.queryForObject("SELECT id FROM mail_lauf", Long.class);
        assertThat(seite)
                .contains("id=\"versand-fortschritt\"", "data-lauf=\"" + lauf + "\"",
                        "data-text-naechste=\"nächste Etappe in {zeit}\"",
                        "data-text-gleich=\"nächste Etappe startet gleich\"")
                .containsPattern("<progress[^>]*data-feld=\"balken\"")
                .containsPattern("<li class=\"admin-etappe admin-etappe--laufend\">\\s*<span[^>]*>1</span>"
                        + "\\s*<span[^>]*>Etappe 1 läuft</span>\\s*</li>");
        for (String feld : List.of("etappe", "pause", "haupt", "fehler", "balken", "status", "hinweis", "ansage")) {
            assertThat(seite).containsOnlyOnce("data-feld=\"" + feld + "\"");
        }
        assertThat(admin.get("/admin").body()).contains("Ein Versand läuft.", "href=\"/produktion/admin/versand\"");

        // Zweiter Start: Vorschau gesperrt, POST startet nichts.
        String gesperrt = admin.get(VORSCHAU).body();
        assertThat(gesperrt).containsPattern("<button[^>]*disabled").contains("href=\"/produktion/admin/versand\"");
        assertThat(text(gesperrt)).contains("Es läuft bereits ein Versand.");
        assertThat(ort(admin.get(SENDEN + "?stand=x"))).isEqualTo(KONTEXT + VORSCHAU);
        assertThat(ort(admin.post(SENDEN, formular(bestaetigung)))).isEqualTo(KONTEXT + VORSCHAU);
        assertThat(text(admin.get(VORSCHAU).body())).contains("Es läuft bereits ein Versand. Es wurde nichts gestartet.");
        assertThat(anzahl("mail_lauf")).isEqualTo(1);

        assertThat(versand.sendeOffene()).isEqualTo(50);
        JsonNode pause = json();
        assertThat(pause.path("laeuft").asBoolean()).isTrue();
        assertThat(pause.path("haupt").asString()).isEqualTo("50 von 70 gesendet");
        assertThat(pause.path("etappe").asString()).isEqualTo("Etappe 1 von 2");
        assertThat(pause.path("pause").asString()).isEqualTo("nächste Etappe in 1:00");
        assertThat(pause.path("restSekunden").asInt()).isEqualTo(60);
        assertThat(pause.path("verarbeitet").asInt()).isEqualTo(50);
        assertThat(pause.path("ansage").asString()).isEqualTo("Etappe 1 von 2, 50 von 70 gesendet.");
        assertThat(pause.path("kacheln").get(0).path("zustand").asString()).isEqualTo("erledigt");
        assertThat(pause.path("kacheln").get(1).path("text").asString()).isEqualTo("Etappe 2 ausstehend");
        uhr.vor(Duration.ofSeconds(18));
        String inDerPause = admin.get(FORTSCHRITT).body();
        assertThat(inDerPause).contains("data-rest=\"42\"");
        assertThat(text(inDerPause)).contains("nächste Etappe in 0:42");
        uhr.vor(Duration.ofSeconds(42));
        assertThat(json().path("pause").asString()).isEqualTo("nächste Etappe startet gleich");

        assertThat(versand.sendeOffene()).isEqualTo(20);
        JsonNode fertig = json();
        assertThat(fertig.path("laeuft").asBoolean()).isFalse();
        assertThat(fertig.path("restSekunden").isNull()).isTrue();
        assertThat(fertig.path("haupt").asString()).isEqualTo("Fertig: 69 von 70 gesendet, 1 fehlgeschlagen.");
        String ende = admin.get(FORTSCHRITT).body();
        assertThat(ende).contains("Fertig: 69 von 70 gesendet, 1 fehlgeschlagen.", "data-laeuft=\"false\"")
                .doesNotContain("versand-fortschritt.js").doesNotContainPattern("<script[^>]*versand-fortschritt");
        assertThat(admin.get("/admin").body()).doesNotContain("Ein Versand läuft.");

        String liste = admin.get("/admin/gaeste").body();
        assertThat(liste.split("Link offen · 14 T\\.", -1)).hasSize(69 + 1);
        assertThat(mailpit.warteAuf(50)).isNotEmpty();
        assertThat(ausgabe.getAll()).doesNotContain("@x.ch", "Karl");
    }

    @Test
    void fehlgeschlageneWaehrendDesLaufsUndKontingent() throws Exception {
        gaeste(3, Sprache.DE);
        doThrow(new MailSendException("abgelehnt")).doCallRealMethod().when(smtp).send(any(MimeMessage.class));
        admin.post(SENDEN, formular(bestaetigung()));
        verbraucheKontingent(499);

        assertThat(versand.sendeOffene()).isEqualTo(2);

        JsonNode stand = json();
        assertThat(stand.path("haupt").asString()).isEqualTo("1 von 3 gesendet");
        assertThat(stand.path("fehler").asString()).isEqualTo("1 fehlgeschlagen");
        assertThat(stand.path("pause").asString()).isEmpty();
        assertThat(stand.path("status").asString())
                .contains("Das Tageskontingent von 500 Mails ist erreicht.", "um 00:00 Uhr");
        assertThat(stand.path("ansage").asString()).contains("Tageskontingent");
        assertThat(stand.path("kacheln").get(0).path("zustand").asString()).isEqualTo("laufend");
    }

    @Test
    void geaenderteEmpfaengerStartenNichts() throws Exception {
        gast("anna@x.ch", "Anna", Sprache.DE);
        HttpResponse<String> bestaetigung = bestaetigung();
        String alterStand = stand(admin.get(VORSCHAU).body());
        long neu = gast("bea@x.ch", "Bea", Sprache.DE);

        // Zwischen Vorschau und Bestaetigung und zwischen Bestaetigung und Start.
        assertThat(ort(admin.get(SENDEN + "?stand=" + alterStand))).isEqualTo(KONTEXT + VORSCHAU);
        admin.get(VORSCHAU);
        assertThat(ort(admin.post(SENDEN, formular(bestaetigung)))).isEqualTo(KONTEXT + VORSCHAU);
        String seite = admin.get(VORSCHAU).body();
        assertThat(seite).contains("role=\"alert\"");
        assertThat(text(seite)).contains("Die Empfänger haben sich seit der Vorschau geändert.", "2 Einladungen senden");
        assertThat(anzahl("mail_auftrag")).isZero();

        HttpResponse<String> zwei = bestaetigung();
        gaeste.loeschen(neu);
        admin.post(SENDEN, formular(zwei));
        assertThat(anzahl("mail_lauf")).isZero();

        // Ohne Stand (z. B. nach dem Login): zur Vorschau, ohne Fehler.
        admin.get(VORSCHAU);
        assertThat(ort(admin.get(SENDEN))).isEqualTo(KONTEXT + VORSCHAU);
        assertThat(admin.get(VORSCHAU).body()).doesNotContain("role=\"alert\"");
    }

    // ----------------------------------------------------------------------- Zugriff

    @Test
    void nurFuerAdministratoren() throws Exception {
        long id = gast("gast@x.ch", "Gast", Sprache.DE);
        jdbc.update("UPDATE konto SET passwort_hash = ? WHERE id = (SELECT konto_id FROM haushalt WHERE id = ?)",
                passwortEncoder.encode("Gast-Passwort-1"), id);
        Browser gast = angemeldet("gast@x.ch", "Gast-Passwort-1");

        for (String pfad : List.of(VORSCHAU, SENDEN, FORTSCHRITT, API)) {
            assertThat(gast.get(pfad).statusCode()).as(pfad).isEqualTo(403);
        }
    }

    /** Die Abfrage der offenen Seite wird umgeleitet, das Neuladen fuehrt zum Login und danach zur Seite, nicht zum JSON. */
    @Test
    void abgelaufeneSessionFuehrtZumLoginUndZurueckZumFortschritt() throws Exception {
        Browser anonym = Browser.http(port, KONTEXT);
        HttpResponse<String> abfrage = anonym.get(API, "Accept", "application/json", "X-Requested-With", "XMLHttpRequest");
        assertThat(abfrage.statusCode()).isEqualTo(302);
        assertThat(ort(abfrage)).isEqualTo(KONTEXT + "/login");
        assertThat(ort(anonym.get(FORTSCHRITT))).isEqualTo(KONTEXT + "/login");
        anonym.get(API, "Accept", "application/json", "X-Requested-With", "XMLHttpRequest");

        HttpResponse<String> login = anonym.post("/login", Map.of("email", Testdaten.ADMIN_EMAIL,
                "passwort", Testdaten.ADMIN_PASSWORT, "_csrf", csrf(anonym.get("/login"))));
        assertThat(ort(login)).contains(KONTEXT + FORTSCHRITT);
    }

    // ------------------------------------------------------------------------ Hilfen

    private Browser angemeldet(String email, String passwort) throws Exception {
        Browser browser = Browser.http(port, KONTEXT);
        HttpResponse<String> antwort = browser.post("/login", Map.of("email", email, "passwort", passwort,
                "_csrf", csrf(browser.get("/login"))));
        assertThat(antwort.statusCode()).isEqualTo(302);
        assertThat(ort(antwort)).doesNotContain("/login");
        return browser;
    }

    /** Bestaetigungsseite zur aktuellen Vorschau. */
    private HttpResponse<String> bestaetigung() throws Exception {
        HttpResponse<String> antwort = admin.get(SENDEN + "?stand=" + stand(admin.get(VORSCHAU).body()));
        assertThat(antwort.statusCode()).isEqualTo(200);
        return antwort;
    }

    private static String stand(String vorschau) {
        Matcher m = STAND.matcher(vorschau);
        assertThat(m.find()).as("Link zur Bestaetigung").isTrue();
        return m.group(1);
    }

    /** Verstecktes Feld und CSRF-Token der Bestaetigungsseite. */
    private static Map<String, String> formular(HttpResponse<String> bestaetigung) {
        Matcher m = Pattern.compile("name=\"stand\" value=\"([0-9a-f]{64})\"").matcher(bestaetigung.body());
        assertThat(m.find()).as("Stand im Formular").isTrue();
        return Map.of("_csrf", csrf(bestaetigung), "stand", m.group(1));
    }

    private String token() throws Exception {
        return csrf(admin.get("/admin"));
    }

    private JsonNode json() throws Exception {
        HttpResponse<String> antwort = admin.get(API, "Accept", "application/json");
        assertThat(antwort.statusCode()).isEqualTo(200);
        return JsonMapper.builder().build().readTree(antwort.body());
    }

    /** Heute schon gesendete einzelne Mails, ohne sie wirklich zu senden. */
    private void verbraucheKontingent(int mails) {
        for (int i = 0; i < mails; i++) {
            jdbc.update("INSERT INTO mail_auftrag (id, typ, prioritaet, status, erstellt_am, gesendet_am)"
                    + " VALUES (?, 'MAGIC_LINK', 'EINZEL', 'GESENDET', ?, ?)", 1_000_000 + i,
                    java.sql.Timestamp.from(MORGEN), java.sql.Timestamp.from(MORGEN));
        }
    }

    /** Sichtbarer Text ohne Tags, Leerraum zusammengefasst. */
    private static String text(String html) {
        return html.replaceAll("<[^>]*>", " ").replaceAll("\\s+", " ");
    }

    private void gaeste(int anzahl, Sprache sprache) {
        for (int i = 1; i <= anzahl; i++) {
            gast("gast" + i + "@x.ch", "Gast" + i, sprache);
        }
    }

    private long gast(String email, String vorname, Sprache sprache) {
        return gaeste.erfassen(new GastDaten("Muster", vorname, email, Set.of(Rolle.HOCHZEIT), sprache)).id();
    }

    private long anzahl(String tabelle) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM " + tabelle, Long.class);
    }
}
