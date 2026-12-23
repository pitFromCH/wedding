package ch.janaclaudio.hochzeit.gaeste;

import static ch.janaclaudio.hochzeit.common.Browser.csrf;
import static ch.janaclaudio.hochzeit.common.Browser.ort;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;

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
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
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
 * Tab „Link offen“ und „Neue Links senden“ ueber echtes HTTP unter {@code /produktion} mit Mailpit und stellbarer
 * Uhr (Story 3.8): Vorschau, Testmail, Lauf, Einloesen, Fehlerliste, Abbrechen und Nachsenden. Etappen zu 2; der
 * Scheduler laeuft nur von Hand. Adressen mit {@code kaputt} lehnt der Mailserver ab, sobald
 * {@link #lehneAb} gesetzt ist.
 */
@SpringBootTest(
        webEnvironment = WebEnvironment.RANDOM_PORT,
        properties = {
                "server.servlet.context-path=/produktion",
                Testdaten.ADMIN_EMAIL_PROPERTY,
                Testdaten.ADMIN_PASSWORT_PROPERTY,
                "app.basis-url=https://hochzeit.example",
                "app.mail.absender=hochzeit@example.ch",
                "app.versand.etappe=2",
                "app.versand.intervall=PT1H"})
@Import({MariaDbKontext.class, MailpitKontext.class, UhrKontext.class})
@ExtendWith(OutputCaptureExtension.class)
@WithMockUser(roles = "ADMINISTRATOR")
class NeueLinksSeitenIT {

    private static final String KONTEXT = "/produktion";
    private static final String TAB = "/admin/gaeste?filter=link-offen";
    private static final String VORSCHAU = "/admin/gaeste/neue-links";
    private static final String SENDEN = VORSCHAU + "/senden";
    private static final String FORTSCHRITT = "/admin/versand";
    private static final String KNOPF = "href=\"/produktion/admin/gaeste/neue-links\">Neue Links senden</a>";
    private static final String VERALTET = "lassen sich nicht mehr einzeln anschreiben";
    private static final Instant MORGEN = Instant.parse("2027-02-01T09:00:00Z");
    private static final Pattern BESTAETIGUNG =
            Pattern.compile("href=\"/produktion(/admin/gaeste/neue-links/senden\\?[^\"]*)\"");
    private static final Pattern LINK = Pattern.compile("https://hochzeit\\.example/produktion(/link/[A-Za-z0-9_-]{43})");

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

    private volatile boolean lehneAb;

    private Browser admin;

    @BeforeEach
    void anmelden() throws Exception {
        Testdaten.leereGaeste(jdbc);
        mailpit.leeren();
        uhr.stelle(MORGEN);
        lehneAb = false;
        doAnswer(aufruf -> {
            MimeMessage mail = aufruf.getArgument(0);
            if (lehneAb && mail.getRecipients(Message.RecipientType.TO)[0].toString().startsWith("kaputt")) {
                throw new MailSendException("abgelehnt");
            }
            return aufruf.callRealMethod();
        }).when(smtp).send(any(MimeMessage.class));
        admin = angemeldet(Testdaten.ADMIN_EMAIL, Testdaten.ADMIN_PASSWORT);
    }

    // --------------------------------------------------------------- Tab und Vorschau

    @Test
    void tabZaehltOffeneUndAbgelaufeneUndFuehrtZurVorschau() throws Exception {
        List<Long> ids = List.of(mitLink("a@x.ch", "Anna", Sprache.DE), mitLink("b@x.ch", "Beat", Sprache.DE),
                mitLink("c@x.fr", "Claire", Sprache.FR), mitLink("d@x.ch", "Dora", Sprache.DE),
                mitLink("e@x.ch", "Emil", Sprache.DE));
        jdbc.update("UPDATE magic_link SET gueltig_bis = ? WHERE konto_id IN (?, ?)",
                Timestamp.from(MORGEN.minus(Duration.ofDays(1))),
                konto(ids.get(3)), konto(ids.get(4)));
        gaeste.sperren(ids.get(4));
        for (int i = 1; i <= 4; i++) {
            setzePasswort(mitLink("p" + i + "@x.ch", "Paul", Sprache.DE), "x");
        }
        gast("neu@x.ch", "Nina", Sprache.DE);

        String tab = admin.get(TAB).body();
        assertThat(tab).containsPattern("class=\"nav-link active\"[^>]*href=\"/produktion/admin/gaeste\\?filter=link-offen\"")
                .contains(KNOPF, "Muster Emil").doesNotContain("Muster Paul", "Muster Nina");
        assertThat(text(tab)).contains("Nicht eingeladen 1 Link offen 5 Gesperrt 1", "Link offen · 10 T.",
                "Link abgelaufen").doesNotContain("??");
        assertThat(tab).containsPattern("admin-chip--gesperrt\">Gesperrt<");
        assertThat(admin.get("/admin/gaeste").body()).doesNotContain(KNOPF);
        assertThat(admin.get("/admin/gaeste?filter=nicht-eingeladen").body()).doesNotContain(KNOPF);
        assertThat(admin.get(TAB + "&q=gibtesnicht").body()).as("Suche aendert nichts").contains(KNOPF);

        String seite = admin.get(VORSCHAU).body();
        assertThat(text(seite)).contains("Neue Links senden", "4 Empfänger", "DE (3) FR (1) IT (0) EN (0)",
                "1 gesperrter Gast ist nicht dabei.", "Betreff Euer neuer Link zu unserer Hochzeit", "Liebe/r Anna",
                "Hier ist ein neuer persönlicher Link für euch.", "Einladung öffnen",
                "Der Link ist 14 Tage gültig und nur einmal verwendbar. Ältere Links sind nicht mehr gültig.",
                "4 neue Links senden").doesNotContain("??", "in den letzten 3 Tagen", "beim letzten Versand");
        assertThat(seite).contains("href=\"/produktion/admin/gaeste?filter=link-offen\">").doesNotContain("/link/");
        assertThat(text(admin.get(VORSCHAU + "?sprache=fr").body())).contains("Votre nouveau lien pour notre mariage",
                "Chère/Cher Claire", "Voici un nouveau lien", "liens précédents");
        assertThat(text(admin.get(VORSCHAU + "?sprache=it").body())).contains("Il vostro nuovo link", "link precedenti");
        assertThat(text(admin.get(VORSCHAU + "?sprache=en").body())).contains("Your new link", "Earlier links");
    }

    @Test
    void leererTabOhneKnopfUndNiemandUebrig() throws Exception {
        gast("neu@x.ch", "Nina", Sprache.DE);
        String tab = admin.get(TAB).body();
        assertThat(text(tab)).contains("Link offen 0");
        assertThat(tab).doesNotContain(KNOPF);

        String leer = admin.get(VORSCHAU).body();
        assertThat(leer).containsPattern("<button[^>]*disabled").doesNotContain("senden?stand=");
        assertThat(text(leer)).contains("Alle eingeladenen Gäste haben ihr Passwort gesetzt.").doesNotContain("gesperrt");

        gaeste.sperren(mitLink("a@x.ch", "Anna", Sprache.DE));
        assertThat(text(admin.get(VORSCHAU).body())).contains("Alle eingeladenen Gäste haben ihr Passwort gesetzt.",
                "1 gesperrter Gast ist nicht dabei.");
        admin.post(SENDEN, Map.of("_csrf", token(), "stand", "x"));
        assertThat(anzahl("mail_lauf")).isZero();
    }

    @Test
    void frischeLinksWerdenGenanntUndBleibenDabei() throws Exception {
        mitLink("a@x.ch", "Anna", Sprache.DE);
        mitLink("b@x.ch", "Beat", Sprache.DE);
        uhr.stelle(MORGEN.minus(Duration.ofDays(1)));
        gaeste.neuenLinkSenden(gast("c@x.ch", "Carla", Sprache.DE));
        uhr.stelle(MORGEN);
        assertThat(text(admin.get(VORSCHAU).body()))
                .contains("1 Empfänger hat in den letzten 3 Tagen schon einen Link bekommen.");
        gaeste.neuenLinkSenden(gast("d@x.ch", "Dora", Sprache.DE));
        assertThat(text(admin.get(VORSCHAU).body())).contains("4 Empfänger",
                "2 Empfänger haben in den letzten 3 Tagen schon einen Link bekommen.", "4 neue Links senden");
    }

    @Test
    void testmailMitDemTextNeuerLink() throws Exception {
        mitLink("c@x.fr", "Claire", Sprache.FR);

        assertThat(ort(admin.post(VORSCHAU + "/testmail", Map.of("_csrf", token(), "sprache", "fr"))))
                .isEqualTo(KONTEXT + VORSCHAU + "?sprache=fr");

        assertThat(text(admin.get(VORSCHAU + "?sprache=fr").body())).contains("Testmail an admin@example.ch gesendet.");
        JsonNode mail = mailAn(Testdaten.ADMIN_EMAIL).getFirst();
        assertThat(mail.path("Subject").asString()).isEqualTo("Votre nouveau lien pour notre mariage");
        assertThat(mail.path("HTML").asString()).contains("Chère/Cher Claire", "Voici un nouveau lien",
                "href=\"https://hochzeit.example/produktion/\"").doesNotContain("/link/", "invitation personnelle");
        assertThat(anzahl("magic_link")).isEqualTo(1);
        assertThat(jdbc.queryForMap("SELECT empfaenger, anrede FROM mail_auftrag WHERE typ = 'TESTMAIL_NEUER_LINK'"))
                .containsEntry("empfaenger", null).containsEntry("anrede", null);
    }

    // --------------------------------------------------------------------- Einzeln

    @Test
    void einzelnZuerstEinladungDanachNeuerLink() throws Exception {
        long id = gast("a@x.ch", "Anna", Sprache.DE);
        for (int i = 0; i < 2; i++) {
            admin.post("/admin/gaeste/" + id + "/link", Map.of("_csrf", token()));
        }
        jdbc.update("UPDATE magic_link SET gueltig_bis = ?", Timestamp.from(MORGEN.minus(Duration.ofDays(1))));
        admin.post("/admin/gaeste/" + id + "/link", Map.of("_csrf", token()));

        assertThat(mailAn("a@x.ch")).extracting(m -> m.path("Subject").asString()).containsExactlyInAnyOrder(
                "Wir heiraten – eure persönliche Einladung", "Euer neuer Link zu unserer Hochzeit",
                "Euer neuer Link zu unserer Hochzeit");
    }

    // ------------------------------------------------------------------------- Lauf

    @Test
    void neuerLinkSetztDasPasswortUndDerAlteGiltNicht(CapturedOutput ausgabe) throws Exception {
        mitLink("a@x.ch", "Anna", Sprache.DE);
        String alt = link(mailAn("a@x.ch").getFirst());
        mailpit.leeren();

        HttpResponse<String> bestaetigung = bestaetigung(VORSCHAU);
        assertThat(text(bestaetigung.body())).contains("1 neuen Link senden?", "1 Gast bekommt eine Mail",
                "Ältere Links gelten dann nicht mehr.").doesNotContain("??");
        assertThat(bestaetigung.body())
                .containsPattern("<a[^>]*href=\"/produktion/admin/gaeste/neue-links\"[^>]*autofocus[^>]*>Abbrechen</a>")
                .doesNotContain("name=\"lauf\"");
        assertThat(ort(admin.post(SENDEN, formular(bestaetigung)))).isEqualTo(KONTEXT + FORTSCHRITT);
        assertThat(text(admin.get(FORTSCHRITT).body())).contains("Versand der neuen Links", "0 von 1 gesendet")
                .doesNotContain("??", "Einladung");
        assertThat(Browser.http(port, KONTEXT).get(alt).statusCode()).as("bis zum Versand gueltig").isEqualTo(200);
        versand.sendeOffene();

        JsonNode mail = mailAn("a@x.ch").getFirst();
        assertThat(mail.path("Subject").asString()).isEqualTo("Euer neuer Link zu unserer Hochzeit");
        assertThat(mail.path("Text").asString()).contains("Liebe/r Anna", "Hier ist ein neuer persönlicher Link",
                "Ältere Links sind nicht mehr gültig.", "Herzlich, Jana & Claudio").doesNotContain("<", "??");
        assertThat(mail.path("HTML").asString()).contains("Hier ist ein neuer persönlicher Link").doesNotContain("??");
        assertThat(text(admin.get(TAB).body())).contains("Link offen · 14 T.");
        String neu = link(mail);
        Browser gast = Browser.http(port, KONTEXT);
        assertThat(text(gast.get(alt).body())).contains("Link nicht mehr gültig");
        HttpResponse<String> gesetzt = gast.post(neu, Map.of("passwort", "Ein-gutes-Passwort", "wiederholung",
                "Ein-gutes-Passwort", "_csrf", csrf(gast.get(neu))));
        assertThat(ort(gesetzt)).isEqualTo(KONTEXT + "/gast");
        assertThat(text(admin.get(TAB).body())).contains("Link offen 0");
        assertThat(ausgabe.getAll()).doesNotContain("a@x.ch", "Anna", neu.substring("/link/".length()));
    }

    @Test
    void geaenderteEmpfaengerOderLaufenderVersandStartenNichts() throws Exception {
        long anna = mitLink("a@x.ch", "Anna", Sprache.DE);
        mitLink("b@x.ch", "Beat", Sprache.DE);
        HttpResponse<String> bestaetigung = bestaetigung(VORSCHAU);
        setzePasswort(anna, "x");
        assertThat(ort(admin.post(SENDEN, formular(bestaetigung)))).isEqualTo(KONTEXT + VORSCHAU);
        String seite = admin.get(VORSCHAU).body();
        assertThat(seite).contains("role=\"alert\"");
        assertThat(text(seite)).contains("Die Empfänger haben sich seit der Vorschau geändert.", "1 neuen Link senden");
        assertThat(anzahl("mail_lauf")).isZero();

        gast("neu@x.ch", "Nina", Sprache.DE);
        HttpResponse<String> neueLinks = bestaetigung(VORSCHAU);
        String einladungen = admin.get("/admin/gaeste/einladungen").body();
        Matcher stand = Pattern.compile("stand=([0-9a-f]{64})").matcher(einladungen);
        assertThat(stand.find()).isTrue();
        admin.post("/admin/gaeste/einladungen/senden", Map.of("_csrf", token(), "stand", stand.group(1)));

        String gesperrt = admin.get(VORSCHAU).body();
        assertThat(gesperrt).containsPattern("<button[^>]*disabled").contains("href=\"/produktion/admin/versand\"");
        assertThat(ort(admin.post(SENDEN, formular(neueLinks)))).isEqualTo(KONTEXT + VORSCHAU);
        assertThat(text(admin.get(VORSCHAU).body())).contains("Es läuft bereits ein Versand. Es wurde nichts gestartet.");
        assertThat(anzahl("mail_lauf")).isEqualTo(1);
    }

    @Test
    void fehlerlisteUndErneutSendenMitDenTextenDerNeuenLinks() throws Exception {
        mitLink("kaputt@x.ch", "Karl", Sprache.DE);
        long bea = mitLink("b@x.ch", "Bea", Sprache.DE);
        mailpit.leeren();
        lehneAb = true;
        admin.post(SENDEN, formular(bestaetigung(VORSCHAU)));
        gaeste.neuenLinkSenden(bea);
        versand.sendeOffene();

        assertThat(text(admin.get(FORTSCHRITT).body())).contains("Fertig: 0 von 2 gesendet, 2 fehlgeschlagen.",
                "Bea Muster b@x.ch Gast hat inzwischen schon einen neuen Link E-Mail korrigieren",
                "An den offenen Empfänger senden");
        long auftrag = jdbc.queryForObject("SELECT MIN(id) FROM mail_auftrag WHERE status = 'FEHLGESCHLAGEN'", Long.class);
        String erneut = "/admin/versand/auftrag/" + auftrag + "/erneut-senden";
        admin.post(erneut, Map.of("_csrf", token()));
        assertThat(text(admin.get(FORTSCHRITT).body())).contains("Der neue Link an Karl Muster wurde nicht gesendet.");
        lehneAb = false;
        admin.post(erneut, Map.of("_csrf", token()));
        assertThat(text(admin.get(FORTSCHRITT).body())).contains("Neuer Link an Karl Muster gesendet.",
                "Fertig: 1 von 2 gesendet, 1 fehlgeschlagen.").doesNotContain("offenen Empfänger");
        assertThat(mailAn("kaputt@x.ch")).singleElement().satisfies(m ->
                assertThat(m.path("Subject").asString()).isEqualTo("Euer neuer Link zu unserer Hochzeit"));
        assertThat(mailAn("b@x.ch")).hasSize(1);
    }

    @Test
    void abbrechenUndNachsendenAnGenauDieOffenen() throws Exception {
        for (int i = 1; i <= 5; i++) {
            mitLink("gast" + i + "@x.ch", "Gast" + i, Sprache.DE);
        }
        mailpit.leeren();
        admin.post(SENDEN, formular(bestaetigung(VORSCHAU)));
        versand.sendeOffene();
        long lauf = jdbc.queryForObject("SELECT id FROM mail_lauf", Long.class);
        admin.post("/admin/versand/" + lauf + "/abbrechen", Map.of("_csrf", token()));

        String nachsenden = VORSCHAU + "?lauf=" + lauf;
        String fortschritt = admin.get(FORTSCHRITT).body();
        assertThat(text(fortschritt)).contains("Abgebrochen: 2 von 5 gesendet.", "An die offenen 3 Empfänger senden");
        assertThat(fortschritt).contains("href=\"/produktion" + nachsenden + "\"");

        String vorschau = admin.get(nachsenden).body();
        assertThat(text(vorschau)).contains("3 Empfänger", "Liebe/r Gast3", "3 neue Links senden",
                "Nur die Empfänger, die beim letzten Versand keine Mail bekommen haben.").doesNotContain("??");
        assertThat(vorschau).contains("href=\"/produktion" + nachsenden + "&amp;sprache=fr\"",
                "name=\"lauf\" value=\"" + lauf + "\"");
        assertThat(ort(admin.post(VORSCHAU + "/testmail",
                Map.of("_csrf", token(), "sprache", "de", "lauf", String.valueOf(lauf)))))
                .isEqualTo(KONTEXT + nachsenden + "&sprache=de");
        assertThat(text(admin.get(VORSCHAU).body())).as("normale Vorschau").contains("5 Empfänger");

        HttpResponse<String> bestaetigung = bestaetigung(nachsenden);
        assertThat(text(bestaetigung.body())).contains("3 neue Links senden?");
        assertThat(bestaetigung.body())
                .containsPattern("<a[^>]*href=\"/produktion" + Pattern.quote(nachsenden) + "\"[^>]*>Abbrechen</a>");
        assertThat(ort(admin.get(SENDEN + "?lauf=" + lauf))).as("ohne stand").isEqualTo(KONTEXT + nachsenden);
        assertThat(ort(admin.post(SENDEN, formular(bestaetigung)))).isEqualTo(KONTEXT + FORTSCHRITT);
        versand.sendeOffene();
        uhr.vor(Duration.ofMinutes(1));
        versand.sendeOffene();
        assertThat(text(admin.get(FORTSCHRITT).body())).contains("Fertig: 3 von 3 gesendet.");
        mailpit.warteAuf(6);
        for (int i = 1; i <= 5; i++) {
            assertThat(mailAn("gast" + i + "@x.ch")).hasSize(1);
        }

        // Der alte Lauf ist nicht mehr der neueste: Hinweis und normale Vorschau, kein Start.
        for (String veraltet : List.of(nachsenden, VORSCHAU + "?lauf=999999", VORSCHAU + "?lauf=abc")) {
            HttpResponse<String> antwort = admin.get(veraltet);
            assertThat(antwort.statusCode()).isEqualTo(200);
            assertThat(text(antwort.body())).contains(VERALTET, "5 Empfänger");
            assertThat(antwort.body()).doesNotContain("lauf=", "name=\"lauf\"");
        }
        assertThat(ort(admin.post(SENDEN, formular(bestaetigung)))).isEqualTo(KONTEXT + VORSCHAU);
        assertThat(text(admin.get(VORSCHAU).body())).contains(VERALTET);
        assertThat(ort(admin.get(SENDEN + "?stand=x&lauf=" + lauf))).isEqualTo(KONTEXT + VORSCHAU);
        assertThat(ort(admin.post(VORSCHAU + "/testmail", Map.of("_csrf", token(), "lauf", String.valueOf(lauf)))))
                .isEqualTo(KONTEXT + VORSCHAU);
        assertThat(anzahl("mail_lauf")).isEqualTo(2);
    }

    @Test
    void geaenderteEmpfaengerBeimNachsendenBleibenBeimNachsenden() throws Exception {
        List<Long> ids = new ArrayList<>();
        for (int i = 1; i <= 4; i++) {
            ids.add(mitLink("gast" + i + "@x.ch", "Gast" + i, Sprache.DE));
        }
        admin.post(SENDEN, formular(bestaetigung(VORSCHAU)));
        versand.sendeOffene();
        long lauf = jdbc.queryForObject("SELECT id FROM mail_lauf", Long.class);
        admin.post("/admin/versand/" + lauf + "/abbrechen", Map.of("_csrf", token()));
        String nachsenden = VORSCHAU + "?lauf=" + lauf;
        HttpResponse<String> bestaetigung = bestaetigung(nachsenden);
        setzePasswort(ids.get(2), "x");

        assertThat(ort(admin.post(SENDEN, formular(bestaetigung)))).isEqualTo(KONTEXT + nachsenden);

        assertThat(text(admin.get(nachsenden).body())).contains("Die Empfänger haben sich seit der Vorschau geändert.",
                "1 Empfänger", "Liebe/r Gast4", "1 neuen Link senden");
        assertThat(anzahl("mail_lauf")).isEqualTo(1);
    }

    @Test
    void nachsendenOhneOffeneNenntDenGrund() throws Exception {
        long id = mitLink("kaputt@x.ch", "Karl", Sprache.DE);
        lehneAb = true;
        admin.post(SENDEN, formular(bestaetigung(VORSCHAU)));
        versand.sendeOffene();
        lehneAb = false;
        gaeste.neuenLinkSenden(id);

        String seite = admin.get(VORSCHAU + "?lauf=" + jdbc.queryForObject("SELECT id FROM mail_lauf", Long.class)).body();
        assertThat(text(seite)).contains("Von diesem Versand braucht niemand mehr einen neuen Link.");
        assertThat(seite).containsPattern("<button[^>]*disabled");
    }

    // ---------------------------------------------------------------------- Zugriff

    @Test
    void nurFuerAdministratorenUndNurMitCsrf() throws Exception {
        setzePasswort(gast("gast@x.ch", "Gast", Sprache.DE), "Gast-Passwort-1");
        mitLink("a@x.ch", "Anna", Sprache.DE);
        Map<String, String> formular = new HashMap<>(formular(bestaetigung(VORSCHAU)));
        Browser gast = angemeldet("gast@x.ch", "Gast-Passwort-1");
        String token = csrf(gast.get("/gast"));

        for (String pfad : List.of(VORSCHAU, SENDEN, VORSCHAU + "?lauf=1")) {
            assertThat(gast.get(pfad).statusCode()).as(pfad).isEqualTo(403);
        }
        for (String pfad : List.of(SENDEN, VORSCHAU + "/testmail")) {
            assertThat(gast.post(pfad, Map.of("_csrf", token, "stand", formular.get("stand"))).statusCode()).as(pfad)
                    .isEqualTo(403);
        }
        formular.remove("_csrf");
        admin.post(SENDEN, formular);
        assertThat(anzahl("mail_lauf")).isZero();
    }

    // ----------------------------------------------------------------------- Hilfen

    private Browser angemeldet(String email, String passwort) throws Exception {
        Browser browser = Browser.http(port, KONTEXT);
        HttpResponse<String> antwort = browser.post("/login", Map.of("email", email, "passwort", passwort,
                "_csrf", csrf(browser.get("/login"))));
        assertThat(ort(antwort)).doesNotContain("/login");
        return browser;
    }

    /** Bestaetigungsseite ueber den Knopf der Vorschau. */
    private HttpResponse<String> bestaetigung(String vorschau) throws Exception {
        Matcher m = BESTAETIGUNG.matcher(admin.get(vorschau).body());
        assertThat(m.find()).as("Link zur Bestaetigung").isTrue();
        HttpResponse<String> antwort = admin.get(m.group(1).replace("&amp;", "&"));
        assertThat(antwort.statusCode()).isEqualTo(200);
        return antwort;
    }

    /** Versteckte Felder der Bestaetigungsseite. */
    private static Map<String, String> formular(HttpResponse<String> bestaetigung) {
        Map<String, String> felder = new HashMap<>(Map.of("_csrf", csrf(bestaetigung)));
        Matcher m = Pattern.compile("name=\"(stand|lauf)\" value=\"([^\"]+)\"").matcher(bestaetigung.body());
        while (m.find()) {
            felder.put(m.group(1), m.group(2));
        }
        assertThat(felder).containsKey("stand");
        return felder;
    }

    private String token() throws Exception {
        return csrf(admin.get("/admin"));
    }

    private List<JsonNode> mailAn(String adresse) {
        return mailpit.nachrichten().stream()
                .filter(m -> adresse.equals(m.path("To").get(0).path("Address").asString()))
                .map(m -> mailpit.nachricht(m.path("ID").asString())).toList();
    }

    private static String link(JsonNode mail) {
        Matcher m = LINK.matcher(mail.path("Text").asString());
        assertThat(m.find()).as("Link in der Mail").isTrue();
        return m.group(1);
    }

    /** Sichtbarer Text ohne Vorlage und Tags, Leerraum zusammengefasst. */
    private static String text(String html) {
        return html.replaceAll("(?s)<template.*?</template>", " ").replaceAll("<[^>]*>", " ")
                .replaceAll("\\s+", " ");
    }

    private long gast(String email, String vorname, Sprache sprache) {
        return gaeste.erfassen(new GastDaten("Muster", vorname, email, Set.of(Rolle.HOCHZEIT), sprache)).id();
    }

    /** Gast mit einem Link von vor 4 Tagen (noch 10 Tage gueltig). */
    private long mitLink(String email, String vorname, Sprache sprache) {
        long id = gast(email, vorname, sprache);
        Instant jetzt = uhr.instant();
        uhr.stelle(jetzt.minus(Duration.ofDays(4)));
        gaeste.neuenLinkSenden(id);
        uhr.stelle(jetzt);
        return id;
    }

    private void setzePasswort(long haushaltId, String passwort) {
        jdbc.update("UPDATE konto SET passwort_hash = ? WHERE id = ?", passwortEncoder.encode(passwort),
                konto(haushaltId));
    }

    private long konto(long haushaltId) {
        return jdbc.queryForObject("SELECT konto_id FROM haushalt WHERE id = ?", Long.class, haushaltId);
    }

    private long anzahl(String tabelle) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM " + tabelle, Long.class);
    }
}
