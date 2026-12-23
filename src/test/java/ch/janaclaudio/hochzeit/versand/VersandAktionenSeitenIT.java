package ch.janaclaudio.hochzeit.versand;

import static ch.janaclaudio.hochzeit.common.Browser.csrf;
import static ch.janaclaudio.hochzeit.common.Browser.ort;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;

import ch.janaclaudio.hochzeit.common.Browser;
import ch.janaclaudio.hochzeit.common.Rolle;
import ch.janaclaudio.hochzeit.common.Sprache;
import ch.janaclaudio.hochzeit.gaeste.service.GaesteVerwaltung;
import ch.janaclaudio.hochzeit.gaeste.service.GastAnsicht;
import ch.janaclaudio.hochzeit.gaeste.service.GastDaten;
import ch.janaclaudio.hochzeit.gaeste.service.SammelAuswahl;
import ch.janaclaudio.hochzeit.gaeste.service.Sammelversand;
import ch.janaclaudio.hochzeit.testbasis.Mailpit;
import ch.janaclaudio.hochzeit.testbasis.MailpitKontext;
import ch.janaclaudio.hochzeit.testbasis.MariaDbKontext;
import ch.janaclaudio.hochzeit.testbasis.Testdaten;
import ch.janaclaudio.hochzeit.testbasis.UhrKontext;
import ch.janaclaudio.hochzeit.testbasis.UhrKontext.StellbareUhr;
import ch.janaclaudio.hochzeit.versand.service.Versand;
import jakarta.mail.Address;
import jakarta.mail.Message;
import jakarta.mail.SendFailedException;
import jakarta.mail.internet.MimeMessage;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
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
 * Fehlerliste, „E-Mail korrigieren“, „Erneut senden“ und „Versand abbrechen“ auf der Fortschrittsseite ueber
 * echtes HTTP unter {@code /produktion} (Story 3.7). Adressen mit {@code kaputt} lehnt der Mailserver ab. Etappen
 * zu 30, damit ein Lauf mit 70 Empfaengern nach 30 Mails wartet.
 */
@SpringBootTest(
        webEnvironment = WebEnvironment.RANDOM_PORT,
        properties = {
                "server.servlet.context-path=/produktion",
                Testdaten.ADMIN_EMAIL_PROPERTY,
                Testdaten.ADMIN_PASSWORT_PROPERTY,
                "app.basis-url=https://hochzeit.example",
                "app.mail.absender=hochzeit@example.ch",
                "app.versand.etappe=30",
                "app.versand.warten=PT1S",
                "app.versand.intervall=PT1H"})
@Import({MariaDbKontext.class, MailpitKontext.class, UhrKontext.class})
@ExtendWith(OutputCaptureExtension.class)
@WithMockUser(roles = "ADMINISTRATOR")
class VersandAktionenSeitenIT {

    private static final String KONTEXT = "/produktion";
    private static final String FORTSCHRITT = "/admin/versand";
    private static final String API = "/api/versand/fortschritt";
    private static final String VORSCHAU = "/admin/gaeste/einladungen";

    @Value("${local.server.port}")
    private int port;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private GaesteVerwaltung gaeste;

    @Autowired
    private Sammelversand sammelversand;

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
        uhr.stelle(Instant.parse("2027-02-01T09:00:00Z"));
        doAnswer(aufruf -> {
            MimeMessage mail = aufruf.getArgument(0);
            Address[] an = mail.getRecipients(Message.RecipientType.TO);
            if (an[0].toString().startsWith("kaputt")) {
                throw new MailSendException(Map.of(mail,
                        new SendFailedException("550 " + an[0], null, new Address[0], new Address[0], an)));
            }
            return aufruf.callRealMethod();
        }).when(smtp).send(any(MimeMessage.class));
        admin = angemeldet(Testdaten.ADMIN_EMAIL, Testdaten.ADMIN_PASSWORT);
    }

    @Test
    void fehlerKorrigierenUndErneutSenden(CapturedOutput ausgabe) throws Exception {
        long id = gast("kaputt@x.ch", "Karl");
        gast("anna@x.ch", "Anna");
        starten();
        String vorher = admin.get(FORTSCHRITT).body();
        assertThat(vorher).containsPattern("id=\"versand-fehler\"[^>]*hidden")
                .contains("<template id=\"versand-fehler-vorlage\">",
                        "action=\"/produktion/admin/versand/auftrag/0/erneut-senden\"",
                        "href=\"/produktion/admin/gaeste/0?zurueck=versand\"");
        assertThat(text(vorher)).doesNotContain("Fehlgeschlagen (");
        // Alles, was js/versand-fortschritt.js zusaetzlich sucht.
        assertThat(vorher).containsOnlyOnce("id=\"versand-stand\"").containsOnlyOnce("id=\"versand-fehler-liste\"");
        for (String feld : List.of("fehlerTitel", "offene", "abbrechen")) {
            assertThat(vorher).containsOnlyOnce("data-feld=\"" + feld + "\"");
        }
        String vorlage = vorher.substring(vorher.indexOf("<template"), vorher.indexOf("</template>"));
        for (String teil : List.of("name", "email", "grund", "aktionen", "korrigieren", "erneut", "senden")) {
            assertThat(vorlage).containsOnlyOnce("data-teil=\"" + teil + "\"");
        }
        assertThat(vorlage).containsPattern("<li[^>]*>\\s*<div[^>]*id=\"fehler-0\"");
        versand.sendeOffene();

        String seite = admin.get(FORTSCHRITT).body();
        assertThat(text(seite)).contains("Fertig: 1 von 2 gesendet, 1 fehlgeschlagen.", "Fehlgeschlagen (1)",
                "Karl Muster kaputt@x.ch Adresse vom Mailserver abgelehnt E-Mail korrigieren Erneut senden",
                "An den offenen Empfänger senden").doesNotContain("550", "??");
        assertThat(seite).doesNotContain("versand-fehler-vorlage").contains("href=\"/produktion" + VORSCHAU + "\"");
        long auftrag = jdbc.queryForObject("SELECT id FROM mail_auftrag WHERE status = 'FEHLGESCHLAGEN'", Long.class);
        JsonNode eintrag = json().path("fehlerliste").get(0);
        assertThat(eintrag.path("id").asLong()).isEqualTo(auftrag);
        assertThat(eintrag.path("haushaltId").asLong()).isEqualTo(id);
        assertThat(eintrag.path("erneut").asBoolean()).isTrue();
        assertThat(seite).contains("data-auftrag=\"" + auftrag + "\" data-stand=\"" + eintrag.path("stand").asString());

        // Erneut fehlgeschlagen: Eintrag bleibt, Fehler-Alert mit Grund.
        assertThat(ort(erneutSenden(auftrag))).isEqualTo(KONTEXT + FORTSCHRITT);
        String erneut = admin.get(FORTSCHRITT).body();
        assertThat(erneut).contains("role=\"alert\"");
        assertThat(text(erneut)).contains(
                "Die Einladung an Karl Muster wurde nicht gesendet. Grund: Adresse vom Mailserver abgelehnt.",
                "Fehlgeschlagen (1)");

        // Korrigieren: Formularfehler behaelt den Ruecksprung, Speichern fuehrt zum Fortschritt.
        String pfad = "/admin/gaeste/" + id;
        HttpResponse<String> formular = admin.get(pfad + "?zurueck=versand");
        assertThat(formular.body()).contains("name=\"zurueck\" value=\"versand\"")
                .containsPattern("href=\"/produktion/admin/versand\"[^>]*>Abbrechen</a>");
        HttpResponse<String> ungueltig = admin.post(pfad, felder(id, "unsinn", "versand", csrf(formular)));
        assertThat(ungueltig.statusCode()).isEqualTo(200);
        assertThat(ungueltig.body()).contains("name=\"zurueck\" value=\"versand\"")
                .containsPattern("href=\"/produktion/admin/versand\"[^>]*>Abbrechen</a>");
        assertThat(ort(admin.post(pfad, felder(id, "karl@x.ch", "versand", csrf(formular)))))
                .isEqualTo(KONTEXT + FORTSCHRITT);
        assertThat(text(admin.get(FORTSCHRITT).body())).contains("Karl Muster karl@x.ch Adresse");

        erneutSenden(auftrag);
        String ende = text(admin.get(FORTSCHRITT).body());
        assertThat(ende).contains("Einladung an Karl Muster gesendet.", "Fertig: 2 von 2 gesendet.")
                .doesNotContain("Fehlgeschlagen (", "Erneut senden");
        assertThat(json().path("offene").asString()).isEmpty();
        assertThat(mailpit.warteAuf(2)).extracting(m -> m.path("To").get(0).path("Address").asString())
                .containsExactlyInAnyOrder("anna@x.ch", "karl@x.ch");
        assertThat(admin.get("/admin/gaeste").body().split("Link offen · 14 T\\.", -1)).hasSize(2 + 1);

        // Veraltete Seite.
        erneutSenden(auftrag);
        assertThat(text(admin.get(FORTSCHRITT).body()))
                .contains("nicht gesendet. Grund: Gast ist schon eingeladen.");
        assertThat(mailpit.warteAuf(2)).hasSize(2);
        assertThat(ausgabe.getAll()).doesNotContain("@x.ch", "Karl");
    }

    @Test
    void ruecksprungNurMitFesterKennung() throws Exception {
        long id = gast("anna@x.ch", "Anna");
        String pfad = "/admin/gaeste/" + id;
        for (String ziel : List.of("liste", "https://boese.example", "//boese.example")) {
            HttpResponse<String> formular = admin.get(pfad + "?zurueck=" + ziel);
            assertThat(formular.body()).doesNotContain("boese");
            assertThat(ort(admin.post(pfad, felder(id, "anna@x.ch", ziel, csrf(formular)))))
                    .isEqualTo(KONTEXT + "/admin/gaeste");
        }
    }

    @Test
    void ruecksprungBleibtBeiVergebenerEmailUndKonflikt() throws Exception {
        long id = gast("anna@x.ch", "Anna");
        gast("bea@x.ch", "Bea");
        String pfad = "/admin/gaeste/" + id;
        String token = csrf(admin.get(pfad + "?zurueck=versand"));
        Map<String, String> veraltet = felder(id, "neu@x.ch", "versand", token);
        veraltet.put("haushaltVersion", "99");

        for (Map<String, String> felder : List.of(felder(id, "bea@x.ch", "versand", token), veraltet)) {
            HttpResponse<String> antwort = admin.post(pfad, felder);
            assertThat(antwort.statusCode()).isEqualTo(200);
            assertThat(antwort.body()).contains("role=\"alert\"", "name=\"zurueck\" value=\"versand\"")
                    .containsPattern("href=\"/produktion/admin/versand\"[^>]*>Abbrechen</a>");
        }
        assertThat(gaeste.finde(id).orElseThrow().email()).isEqualTo("anna@x.ch");
    }

    /** Der Scheduler steckt in SMTP: alle drei Sofort-Aktionen melden „noch unterwegs“, nicht „nicht gesendet“. */
    @Test
    void offenerAusgangIstEinHinweisKeinFehler() throws Exception {
        long karl = gast("kaputt@x.ch", "Karl");
        starten();
        versand.sendeOffene();
        long auftrag = jdbc.queryForObject("SELECT id FROM mail_auftrag", Long.class);
        admin.post("/admin/gaeste/" + karl, felder(karl, "karl@x.ch", "versand", csrf(admin.get("/admin"))));
        admin.get(FORTSCHRITT);
        long anna = gast("anna@x.ch", "Anna");
        gast("offen@x.ch", "Olga");
        versand.neuerLinkAuftrag(jdbc.queryForObject("SELECT konto_id FROM haushalt WHERE id = ?", Long.class,
                gast("bea@x.ch", "Bea")), "Bea");
        CountDownLatch inSmtp = new CountDownLatch(1);
        CountDownLatch weiter = new CountDownLatch(1);
        doAnswer(aufruf -> {
            inSmtp.countDown();
            assertThat(weiter.await(30, TimeUnit.SECONDS)).isTrue();
            return null;
        }).when(smtp).send(any(MimeMessage.class));
        try (ExecutorService scheduler = Executors.newSingleThreadExecutor()) {
            Future<Integer> durchgang = scheduler.submit(versand::sendeOffene);
            try {
                assertThat(inSmtp.await(20, TimeUnit.SECONDS)).isTrue();
                erneutSenden(auftrag);
                pruefeHinweis(FORTSCHRITT, "Die Mail an Karl Muster ist noch unterwegs");
                admin.post("/admin/gaeste/" + anna + "/link", Map.of("_csrf", csrf(admin.get("/admin"))));
                pruefeHinweis("/admin/gaeste", "Die Mail an Anna Muster ist noch unterwegs");
                admin.post(VORSCHAU + "/testmail", Map.of("_csrf", csrf(admin.get("/admin"))));
                pruefeHinweis(VORSCHAU, "Die Testmail an admin@example.ch ist noch unterwegs");
            } finally {
                weiter.countDown();
            }
            assertThat(durchgang.get()).isEqualTo(4);
        }
        assertThat(json().path("haupt").asString()).isEqualTo("Fertig: 1 von 1 gesendet.");
    }

    private void pruefeHinweis(String pfad, String text) throws Exception {
        String seite = admin.get(pfad).body();
        assertThat(text(seite)).contains(text).doesNotContain("nicht gesendet", "??");
        assertThat(seite).contains("alert admin-info\" role=\"status\"").doesNotContain("role=\"alert\"");
    }

    @Test
    void gesperrtOhneErneutSendenUndGeloeschtOhneAktionen() throws Exception {
        long gesperrt = gast("kaputt1@x.ch", "Karl");
        long geloescht = gast("kaputt2@x.ch", "Lisa");
        starten();
        versand.sendeOffene();
        List<Long> auftraege = jdbc.queryForList("SELECT id FROM mail_auftrag ORDER BY id", Long.class);
        gaeste.sperren(gesperrt);
        gaeste.loeschen(geloescht);

        String seite = admin.get(FORTSCHRITT).body();
        assertThat(text(seite)).contains("Fehlgeschlagen (2)", "Karl Muster kaputt1@x.ch", "Gelöschter Gast")
                .doesNotContain("Lisa", "kaputt2", "offenen Empfänger");
        assertThat(seite).doesNotContain("/erneut-senden").containsOnlyOnce(">E-Mail korrigieren<");

        erneutSenden(auftraege.get(0));
        assertThat(text(admin.get(FORTSCHRITT).body())).contains("Grund: Gast gesperrt.");
        erneutSenden(auftraege.get(1));
        assertThat(text(admin.get(FORTSCHRITT).body())).contains("Es wurde nichts gesendet. Grund: Gast gelöscht.");
    }

    @Test
    void abbrechenMitRueckfrageUndNeuerLaufAnDieOffenen() throws Exception {
        for (int i = 1; i <= 70; i++) {
            gast("gast" + i + "@x.ch", "Gast" + i);
        }
        starten();
        versand.sendeOffene();
        long lauf = jdbc.queryForObject("SELECT id FROM mail_lauf", Long.class);
        String pfad = "/admin/versand/" + lauf + "/abbrechen";
        String laufend = admin.get(FORTSCHRITT).body();
        assertThat(laufend).containsPattern("<a[^>]*href=\"/produktion" + pfad + "\">Versand abbrechen</a>");
        assertThat(json().path("abbrechbar").asBoolean()).isTrue();

        HttpResponse<String> frage = admin.get(pfad);
        assertThat(text(frage.body())).contains("Versand abbrechen?", "40 Empfänger bekommen").doesNotContain("??");
        assertThat(frage.body()).containsPattern("<a[^>]*autofocus[^>]*>Zurück</a>").doesNotContain("<script>");
        assertThat(json().path("laeuft").asBoolean()).as("noch nichts abgebrochen").isTrue();
        assertThat(ort(admin.post(pfad, Map.of("_csrf", csrf(frage))))).isEqualTo(KONTEXT + FORTSCHRITT);

        String seite = admin.get(FORTSCHRITT).body();
        assertThat(text(seite)).contains("Abgebrochen: 30 von 70 gesendet.", "Etappe 2 abgebrochen",
                "An die offenen 40 Empfänger senden").doesNotContain("??", "fehlgeschlagen");
        assertThat(seite).contains("admin-etappe--abgebrochen", "data-laeuft=\"false\"")
                .containsPattern("<a[^>]*data-feld=\"abbrechen\"[^>]*hidden");
        assertThat(admin.get("/admin").body()).doesNotContain("Ein Versand läuft.");
        assertThat(text(admin.get(VORSCHAU).body())).contains("40 Empfänger", "40 Einladungen senden");

        // Rueckfrage und POST nochmals: gleicher Hinweis.
        admin.get(pfad);
        assertThat(text(admin.get(FORTSCHRITT).body())).contains("Der Versand ist schon abgebrochen.");
        admin.post(pfad, Map.of("_csrf", csrf(frage)));
        assertThat(text(admin.get(FORTSCHRITT).body())).contains("Der Versand ist schon abgebrochen.");

        // Neuer Lauf; die alte Bestaetigung laesst ihn unberuehrt.
        starten();
        String andererLauf = "Dieser Versand ist schon beendet. Inzwischen läuft ein neuer, er geht unverändert weiter.";
        admin.post(pfad, Map.of("_csrf", csrf(frage)));
        assertThat(text(admin.get(FORTSCHRITT).body())).contains(andererLauf, "0 von 40 gesendet");
        assertThat(ort(admin.get(pfad))).isEqualTo(KONTEXT + FORTSCHRITT);
        assertThat(text(admin.get(FORTSCHRITT).body())).contains(andererLauf, "0 von 40 gesendet");
        versand.sendeOffene();
        uhr.vor(Duration.ofMinutes(1));
        versand.sendeOffene();
        assertThat(json().path("haupt").asString()).isEqualTo("Fertig: 40 von 40 gesendet.");
        assertThat(jdbc.queryForObject("SELECT COUNT(DISTINCT konto_id) FROM magic_link", Long.class)).isEqualTo(70);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM magic_link", Long.class)).isEqualTo(70);

        // Zu spaet: Rueckfrage und POST aendern nichts.
        long neuer = jdbc.queryForObject("SELECT MAX(id) FROM mail_lauf", Long.class);
        String neu = "/admin/versand/" + neuer + "/abbrechen";
        assertThat(ort(admin.get(neu))).isEqualTo(KONTEXT + FORTSCHRITT);
        assertThat(text(admin.get(FORTSCHRITT).body())).contains("Der Versand ist schon fertig.");
        admin.post(neu, Map.of("_csrf", csrf(frage)));
        assertThat(text(admin.get(FORTSCHRITT).body())).contains("Der Versand ist schon fertig.",
                "Fertig: 40 von 40 gesendet.");
    }

    @Test
    void abgebrochenMitFehlgeschlagenen() throws Exception {
        gast("kaputt@x.ch", "Karl");
        for (int i = 1; i <= 30; i++) {
            gast("gast" + i + "@x.ch", "Gast" + i);
        }
        starten();
        versand.sendeOffene();
        String frage = "/admin/versand/" + jdbc.queryForObject("SELECT id FROM mail_lauf", Long.class) + "/abbrechen";
        assertThat(text(admin.get(frage).body())).contains("1 Empfänger bekommt");
        admin.post(frage, Map.of("_csrf", csrf(admin.get(frage))));

        assertThat(json().path("haupt").asString()).isEqualTo("Abgebrochen: 29 von 31 gesendet, 1 fehlgeschlagen.");
        assertThat(json().path("offene").asString()).isEqualTo("An die offenen 2 Empfänger senden");
    }

    @Test
    void nurFuerAdministratorenUndNurMitCsrf() throws Exception {
        long id = gast("gast@x.ch", "Gast");
        gast("kaputt@x.ch", "Karl");
        starten();
        long lauf = jdbc.queryForObject("SELECT id FROM mail_lauf", Long.class);
        long auftrag = jdbc.queryForObject("SELECT MAX(id) FROM mail_auftrag", Long.class);
        jdbc.update("UPDATE konto SET passwort_hash = ? WHERE id = (SELECT konto_id FROM haushalt WHERE id = ?)",
                passwortEncoder.encode("Gast-Passwort-1"), id);
        Browser gast = angemeldet("gast@x.ch", "Gast-Passwort-1");
        String token = csrf(gast.get("/gast"));
        String abbrechen = "/admin/versand/" + lauf + "/abbrechen";
        String erneut = "/admin/versand/auftrag/" + auftrag + "/erneut-senden";

        assertThat(gast.get(abbrechen).statusCode()).isEqualTo(403);
        assertThat(gast.post(abbrechen, Map.of("_csrf", token)).statusCode()).isEqualTo(403);
        assertThat(gast.post(erneut, Map.of("_csrf", token)).statusCode()).isEqualTo(403);
        assertThat(json().path("laeuft").asBoolean()).isTrue();

        admin.post(abbrechen, Map.of());
        assertThat(json().path("laeuft").asBoolean()).as("ohne CSRF-Token").isTrue();
    }

    // ------------------------------------------------------------------------ Hilfen

    private void starten() {
        sammelversand.starten(SammelAuswahl.EINLADUNGEN, sammelversand.vorschau(SammelAuswahl.EINLADUNGEN, Optional.empty()).stand());
    }

    private HttpResponse<String> erneutSenden(long auftrag) throws Exception {
        return admin.post("/admin/versand/auftrag/" + auftrag + "/erneut-senden",
                Map.of("_csrf", csrf(admin.get("/admin"))));
    }

    private Map<String, String> felder(long id, String email, String zurueck, String csrf) {
        GastAnsicht gast = gaeste.finde(id).orElseThrow();
        Map<String, String> felder = new HashMap<>(Map.of("_csrf", csrf, "name", gast.name(), "vorname",
                gast.vorname(), "email", email, "rollen", "HOCHZEIT", "sprache", "DE", "zurueck", zurueck));
        felder.put("haushaltVersion", String.valueOf(gast.haushaltVersion()));
        felder.put("kontoVersion", String.valueOf(gast.kontoVersion()));
        return felder;
    }

    private Browser angemeldet(String email, String passwort) throws Exception {
        Browser browser = Browser.http(port, KONTEXT);
        HttpResponse<String> antwort = browser.post("/login", Map.of("email", email, "passwort", passwort,
                "_csrf", csrf(browser.get("/login"))));
        assertThat(ort(antwort)).doesNotContain("/login");
        return browser;
    }

    private JsonNode json() throws Exception {
        return JsonMapper.builder().build().readTree(admin.get(API, "Accept", "application/json").body());
    }

    /** Sichtbarer Text ohne Vorlage und Tags, Leerraum zusammengefasst. */
    private static String text(String html) {
        return html.replaceAll("(?s)<template.*?</template>", " ").replaceAll("<[^>]*>", " ")
                .replaceAll("\\s+", " ");
    }

    private long gast(String email, String vorname) {
        return gaeste.erfassen(new GastDaten("Muster", vorname, email, Set.of(Rolle.HOCHZEIT), Sprache.DE)).id();
    }
}
