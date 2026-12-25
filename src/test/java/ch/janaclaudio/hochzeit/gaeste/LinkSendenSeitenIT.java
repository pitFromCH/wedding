package ch.janaclaudio.hochzeit.gaeste;

import static ch.janaclaudio.hochzeit.common.Browser.csrf;
import static ch.janaclaudio.hochzeit.common.Browser.ort;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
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
import jakarta.mail.internet.MimeMessage;
import java.net.http.HttpResponse;
import java.sql.Timestamp;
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
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import tools.jackson.databind.JsonNode;

/**
 * „Neuen Link senden“ ueber echtes HTTP unter {@code /produktion} mit Mailpit (Story 3.1): Menuepunkt
 * als POST-Formular mit CSRF, Flash mit dem echten Ausgang, Spalte Einladung mit Resttagen, Mail in
 * der Profilsprache mit Link aus der Basis-URL; Gesperrte ohne Menuepunkt und mit Fehler beim
 * direkten POST, SMTP-Fehler als Fehler-Alert.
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
@Import({MariaDbKontext.class, MailpitKontext.class})
@ExtendWith(OutputCaptureExtension.class)
class LinkSendenSeitenIT {

    private static final String KONTEXT = "/produktion";

    @Value("${local.server.port}")
    private int port;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private GaesteVerwaltung gaeste;

    @Autowired
    private Mailpit mailpit;

    @MockitoSpyBean
    private JavaMailSender smtp;

    private Browser admin;

    @BeforeEach
    void anmelden() throws Exception {
        Testdaten.leereGaeste(jdbc);
        mailpit.leeren();
        admin = Browser.http(port, KONTEXT);
        HttpResponse<String> seite = admin.get("/login");
        HttpResponse<String> antwort = admin.post("/login", Map.of(
                "email", Testdaten.ADMIN_EMAIL, "passwort", Testdaten.ADMIN_PASSWORT, "_csrf", csrf(seite)));
        assertThat(antwort.statusCode()).isEqualTo(302);
    }

    @Test
    void einladenSendetMailUndZeigtFlashUndSpalte(CapturedOutput ausgabe) throws Exception {
        long id = gast("Dubois", "Claire", "claire@example.fr", Sprache.FR);

        String liste = admin.get("/admin/gaeste").body();
        assertThat(liste)
                .contains("Nicht eingeladen")
                .contains("action=\"/produktion/admin/gaeste/" + id + "/link\"")
                .contains(">Neuen Link senden</button>");

        HttpResponse<String> antwort = admin.post("/admin/gaeste/" + id + "/link", Map.of("_csrf", csrf(
                admin.get("/admin/gaeste"))));
        assertThat(antwort.statusCode()).isEqualTo(302);
        assertThat(ort(antwort)).isEqualTo(KONTEXT + "/admin/gaeste");

        String danach = admin.get("/admin/gaeste").body();
        assertThat(danach)
                .contains("Neuer Link an Claire Dubois gesendet.")
                .contains("role=\"status\"")
                .contains("Link offen · 14 T.")
                .doesNotContain("admin-fehler", "??");

        List<JsonNode> mails = mailpit.warteAuf(1);
        assertThat(mails).hasSize(1);
        JsonNode mail = mailpit.nachricht(mails.getFirst().path("ID").asString());
        assertThat(mail.path("From").path("Name").asString()).isEqualTo("Jana & Claudio");
        assertThat(mail.path("Subject").asString()).isEqualTo("Nous nous marions – votre invitation personnelle");
        assertThat(mail.path("HTML").asString())
                .contains("Chère/Cher Claire")
                .containsPattern("href=\"https://hochzeit\\.example/produktion/link/[A-Za-z0-9_-]{43}\"")
                .contains("src=\"cid:kopfbild\"")
                .doesNotContainPattern("<img[^>]+src=\"(?!cid:)");
        assertThat(mail.path("Text").asString())
                .containsPattern("https://hochzeit\\.example/produktion/link/[A-Za-z0-9_-]{43}");
        assertThat(mailpit.quelle(mails.getFirst().path("ID").asString()))
                .contains("multipart/alternative").contains("text/plain").contains("text/html")
                .contains("multipart/related").contains("image/jpeg").contains("Content-ID: <kopfbild>");
        assertThat(ausgabe.getAll()).doesNotContain("claire@example.fr");
    }

    @Test
    void abgelaufenerLinkMitMenuepunkt() throws Exception {
        long id = gast("Muster", "Anna", "anna@x.ch", Sprache.DE);
        admin.post("/admin/gaeste/" + id + "/link", Map.of("_csrf", csrf(admin.get("/admin/gaeste"))));
        jdbc.update("UPDATE magic_link SET erstellt_am = ?, gueltig_bis = ?",
                Timestamp.from(Instant.now().minus(Duration.ofDays(15))),
                Timestamp.from(Instant.now().minus(Duration.ofDays(1))));

        String liste = admin.get("/admin/gaeste").body();
        assertThat(liste)
                .contains("Link abgelaufen")
                .contains(">Neuen Link senden</button>");
    }

    @Test
    void gastMitPasswortBekommtMailZumZuruecksetzen() throws Exception {
        long id = gast("Dubois", "Claire", "claire@example.fr", Sprache.FR);
        jdbc.update("UPDATE konto SET passwort_hash = '{noop}alt' WHERE email = ?", "claire@example.fr");

        String liste = admin.get("/admin/gaeste").body();
        assertThat(liste)
                .contains("Passwort gesetzt")
                .contains("action=\"/produktion/admin/gaeste/" + id + "/link\"");
        admin.post("/admin/gaeste/" + id + "/link", Map.of("_csrf", csrf(admin.get("/admin/gaeste"))));

        assertThat(admin.get("/admin/gaeste").body())
                .contains("Neuer Link an Claire Dubois gesendet.")
                .contains("Passwort gesetzt")
                .doesNotContain("admin-fehler", "??");
        List<JsonNode> mails = mailpit.warteAuf(1);
        assertThat(mails).hasSize(1);
        JsonNode mail = mailpit.nachricht(mails.getFirst().path("ID").asString());
        assertThat(mail.path("Subject").asString()).isEqualTo("Choisir un nouveau mot de passe");
        Matcher link = Pattern.compile("https://hochzeit\\.example/produktion(/link/[A-Za-z0-9_-]{43})")
                .matcher(mail.path("Text").asString());
        assertThat(link.find()).isTrue();

        Browser gast = Browser.http(port, KONTEXT);
        HttpResponse<String> gesetzt = gast.post(link.group(1), Map.of("passwort", "neues-passwort-27",
                "wiederholung", "neues-passwort-27", "_csrf", csrf(gast.get(link.group(1)))));
        assertThat(gesetzt.statusCode()).isEqualTo(302);
        assertThat(jdbc.queryForObject("SELECT passwort_hash FROM konto WHERE email = ?", String.class,
                "claire@example.fr")).isNotEqualTo("{noop}alt");
    }

    @Test
    void gesperrterGastOhneMenuepunktUndDirekterPostMeldetFehler() throws Exception {
        long id = gast("Muster", "Anna", "anna@x.ch", Sprache.DE);
        jdbc.update("UPDATE konto SET passwort_hash = '{noop}x' WHERE email = ?", "anna@x.ch");
        admin.post("/admin/gaeste/" + id + "/sperren", Map.of("_csrf", csrf(admin.get("/admin/gaeste"))));

        String liste = admin.get("/admin/gaeste").body();
        assertThat(liste).contains("Gesperrt").doesNotContain("Neuen Link senden");

        HttpResponse<String> antwort = admin.post("/admin/gaeste/" + id + "/link", Map.of("_csrf", csrf(
                admin.get("/admin/gaeste/" + id))));
        assertThat(antwort.statusCode()).isEqualTo(302);
        String danach = admin.get("/admin/gaeste").body();
        assertThat(danach)
                .contains("role=\"alert\"")
                .contains("Anna Muster ist gesperrt und bekommt keinen Link.");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM mail_auftrag", Long.class)).isZero();
        assertThat(mailpit.nachrichten()).isEmpty();
    }

    @Test
    void smtpFehlerZeigtFehlerAlert(CapturedOutput ausgabe) throws Exception {
        long id = gast("Muster", "Anna", "anna@x.ch", Sprache.DE);
        doThrow(new MailSendException("anna@x.ch: connection refused")).when(smtp).send(any(MimeMessage.class));

        admin.post("/admin/gaeste/" + id + "/link", Map.of("_csrf", csrf(admin.get("/admin/gaeste"))));

        String danach = admin.get("/admin/gaeste").body();
        assertThat(danach)
                .contains("Der Link an Anna Muster konnte nicht gesendet werden.")
                .contains("Nicht eingeladen");
        assertThat(jdbc.queryForObject("SELECT status FROM mail_auftrag", String.class)).isEqualTo("FEHLGESCHLAGEN");
        assertThat(ausgabe.getAll()).doesNotContain("anna@x.ch");
    }

    @Test
    void unbekannterGastGibt404() throws Exception {
        HttpResponse<String> antwort = admin.post("/admin/gaeste/999999/link", Map.of("_csrf", csrf(
                admin.get("/admin/gaeste"))));
        assertThat(antwort.statusCode()).isEqualTo(404);
    }

    private long gast(String name, String vorname, String email, Sprache sprache) {
        SecurityContextHolder.getContext().setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                Testdaten.ADMIN_EMAIL, null, AuthorityUtils.createAuthorityList("ROLE_ADMINISTRATOR")));
        try {
            return gaeste.erfassen(new GastDaten(name, vorname, email, Set.of(Rolle.HOCHZEIT), sprache)).id();
        } finally {
            SecurityContextHolder.clearContext();
        }
    }
}
