package ch.janaclaudio.hochzeit.versand;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;

import ch.janaclaudio.hochzeit.common.Rolle;
import ch.janaclaudio.hochzeit.common.Sprache;
import ch.janaclaudio.hochzeit.gaeste.service.GaesteVerwaltung;
import ch.janaclaudio.hochzeit.gaeste.service.GastDaten;
import ch.janaclaudio.hochzeit.gaeste.service.SammelAuswahl;
import ch.janaclaudio.hochzeit.gaeste.service.Sammelversand;
import ch.janaclaudio.hochzeit.testbasis.Chromium;
import ch.janaclaudio.hochzeit.testbasis.MariaDbKontext;
import ch.janaclaudio.hochzeit.testbasis.Testdaten;
import ch.janaclaudio.hochzeit.testbasis.UhrKontext;
import ch.janaclaudio.hochzeit.testbasis.UhrKontext.StellbareUhr;
import ch.janaclaudio.hochzeit.versand.service.Massenversand;
import ch.janaclaudio.hochzeit.versand.service.Versand;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Route;
import jakarta.mail.Message;
import jakarta.mail.internet.MimeMessage;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import java.util.regex.Pattern;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

/**
 * {@code js/versand-fortschritt.js} im echten Browser (Story 4.1): Nachladen, Pause, Ende, Neuladen bei
 * abgelaufener Session und Fehlerliste mit Fokus. Etappen zu 2, die Uhren von Server und Browser stehen; der
 * Versand laeuft nur von Hand.
 */
@SpringBootTest(
        webEnvironment = WebEnvironment.RANDOM_PORT,
        properties = {
                "server.servlet.context-path=/produktion",
                Testdaten.ADMIN_EMAIL_PROPERTY,
                Testdaten.ADMIN_PASSWORT_PROPERTY,
                "app.versand.etappe=2",
                "app.versand.pause=PT1M",
                "app.versand.warten=PT1S",
                "app.versand.intervall=PT1H"})
@Import({MariaDbKontext.class, UhrKontext.class})
@WithMockUser(roles = "ADMINISTRATOR")
@Timeout(120)
class VersandFortschrittBrowserIT {

    private static final Instant MORGEN = Instant.parse("2027-02-01T09:00:00Z");
    private static final Pattern API = Pattern.compile("/api/versand/fortschritt$");
    private static final int INTERVALL = 5000;

    private static Chromium chromium;

    @Value("${local.server.port}")
    private int port;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private GaesteVerwaltung gaeste;

    @Autowired
    private Sammelversand sammelversand;

    @Autowired
    private Massenversand massenversand;

    @Autowired
    private Versand versand;

    @Autowired
    private StellbareUhr uhr;

    @MockitoSpyBean
    private JavaMailSender smtp;

    private Page seite;

    /** Abfragen des JSON seit dem Oeffnen der Seite. */
    private final AtomicInteger abfragen = new AtomicInteger();

    @BeforeAll
    static void browserStarten() {
        chromium = new Chromium();
    }

    @AfterAll
    static void browserBeenden() {
        chromium.close();
    }

    @BeforeEach
    void leer() {
        Testdaten.leereGaeste(jdbc);
        uhr.stelle(MORGEN);
        doAnswer(aufruf -> {
            MimeMessage mail = aufruf.getArgument(0);
            if (mail.getRecipients(Message.RecipientType.TO)[0].toString().startsWith("kaputt")) {
                throw new MailSendException("abgelehnt");
            }
            return null;
        }).when(smtp).send(any(MimeMessage.class));
    }

    @AfterEach
    void aufraeumen() {
        chromium.schliesseSeiten();
    }

    // ------------------------------------------------------- Nachladen, Pause, Ende

    @Test
    void laedtNachZaehltDiePauseUndHoertAmEndeAuf() {
        gaeste("anna@x.ch", "bea@x.ch", "carl@x.ch");
        starten();
        oeffnen();
        assertThat(feld("haupt")).hasText("0 von 3 gesendet");
        assertThat(feld("pause")).hasText("");
        assertThat(kachel(1)).hasClass("admin-etappe admin-etappe--laufend");

        assertThat(versand.sendeOffene()).isEqualTo(2);
        seite.clock().runFor(INTERVALL - 1);
        assertThat(abfragen).as("erst nach 5 s").hasValue(0);
        laden(1);
        assertThat(feld("haupt")).hasText("2 von 3 gesendet");
        assertThat(feld("pause")).hasText("nächste Etappe in 1:00");
        assertThat(feld("balken")).hasJSProperty("value", 2);
        assertThat(kachel(1)).hasClass("admin-etappe admin-etappe--erledigt");
        assertThat(feld("hinweis")).isVisible();
        assertThat(feld("abbrechen")).isVisible();
        assertThat(feld("offene")).isHidden();

        uhr.vor(Duration.ofSeconds(49));
        laden(INTERVALL);
        assertThat(feld("pause")).hasText("nächste Etappe in 0:11");
        seite.clock().runFor(1000);
        assertThat(feld("pause")).hasText("nächste Etappe in 0:10");
        seite.clock().runFor(1000);
        assertThat(feld("pause")).hasText("nächste Etappe in 0:09");

        uhr.vor(Duration.ofSeconds(9));
        laden(INTERVALL - 2000);
        assertThat(feld("pause")).hasText("nächste Etappe in 0:02");
        seite.clock().runFor(2000);
        assertThat(feld("pause")).hasText("nächste Etappe startet gleich");

        uhr.vor(Duration.ofSeconds(2));
        assertThat(versand.sendeOffene()).isEqualTo(1);
        laden(INTERVALL - 2000);
        assertThat(feld("haupt")).hasText("Fertig: 3 von 3 gesendet.");
        assertThat(feld("pause")).hasText("");
        assertThat(feld("hinweis")).isHidden();
        assertThat(feld("abbrechen")).isHidden();
        assertThat(seite.locator("#versand-stand")).not().isFocused();
        assertThat(kachel(2)).hasClass("admin-etappe admin-etappe--erledigt");

        int bisher = abfragen.get();
        seite.clock().runFor(4 * INTERVALL);
        assertThat(abfragen).as("fertig: keine Abfragen mehr").hasValue(bisher);
    }

    @Test
    void inDerPauseGeladeneSeiteZaehltSofort() {
        gaeste("anna@x.ch", "bea@x.ch", "carl@x.ch");
        starten();
        versand.sendeOffene();
        oeffnen();
        assertThat(feld("pause")).hasText("nächste Etappe in 1:00");
        seite.clock().runFor(1000);
        assertThat(feld("pause")).hasText("nächste Etappe in 0:59");
        assertThat(abfragen).hasValue(0);
    }

    @Test
    void fertigerLaufFragtNichtNach() {
        gaeste("anna@x.ch");
        starten();
        versand.sendeOffene();
        oeffnen();
        seite.clock().runFor(3 * INTERVALL);
        assertThat(abfragen).hasValue(0);
    }

    @Test
    void abgebrochenerLaufBietetDieOffenenAn() {
        gaeste("anna@x.ch", "bea@x.ch", "carl@x.ch");
        starten();
        oeffnen();
        feld("abbrechen").focus();
        versand.sendeOffene();
        laden(INTERVALL);
        assertThat(feld("haupt")).hasText("2 von 3 gesendet");
        assertThat(feld("abbrechen")).isFocused();

        massenversand.abbrechen(laufId());
        laden(INTERVALL);
        assertThat(feld("haupt")).hasText("Abgebrochen: 2 von 3 gesendet.");
        assertThat(feld("offene")).isVisible();
        assertThat(feld("offene")).hasText("An den offenen Empfänger senden");
        assertThat(feld("abbrechen")).isHidden();
        assertThat(seite.locator("#versand-stand")).isFocused();
    }

    // ------------------------------------------------------------------- Neuladen

    @Test
    void abgelaufeneSessionFuehrtZumLogin() {
        gaeste("anna@x.ch");
        starten();
        oeffnen();
        seite.context().clearCookies();
        seite.clock().runFor(INTERVALL);
        assertThat(seite).hasURL(basis() + "/login");
    }

    @Test
    void verboteneAbfrageLaedtDieSeiteNeu() {
        gaeste("anna@x.ch");
        starten();
        for (int status : new int[] {401, 403}) {
            oeffnen();
            antworteEinmal(route -> route.fulfill(new Route.FulfillOptions().setStatus(status)));
            markiere();
            seite.clock().runFor(INTERVALL);
            seite.waitForCondition(() -> !markiert());
            assertThat(feld("haupt")).hasText("0 von 1 gesendet");
            chromium.schliesseSeiten();
        }
    }

    @Test
    void neuerLaufLaedtDieSeiteNeu() {
        gaeste("anna@x.ch", "bea@x.ch", "carl@x.ch");
        starten();
        oeffnen();
        versand.sendeOffene();
        massenversand.abbrechen(laufId());
        starten();
        markiere();
        seite.clock().runFor(INTERVALL);
        seite.waitForCondition(() -> !markiert());
        assertThat(feld("haupt")).hasText("0 von 1 gesendet");
    }

    @Test
    void nachFehlerOderNetzausfallGehtEsOhneNeuladenWeiter() {
        gaeste("anna@x.ch", "bea@x.ch", "carl@x.ch");
        starten();
        oeffnen();
        versand.sendeOffene();
        markiere();
        List<Consumer<Route>> stoerungen = List.of(
                route -> route.fulfill(new Route.FulfillOptions().setStatus(500).setBody("{}")), Route::abort);
        for (Consumer<Route> stoerung : stoerungen) {
            AtomicInteger gestoert = antworteEinmal(stoerung);
            seite.clock().runFor(INTERVALL);
            seite.waitForCondition(() -> gestoert.get() == 1);
            // Den naechsten Versuch plant das Skript erst nach der gestoerten Antwort.
            seite.waitForTimeout(200);
            assertThat(feld("haupt")).hasText("0 von 3 gesendet");
        }
        laden(INTERVALL);
        assertThat(feld("haupt")).hasText("2 von 3 gesendet");
        assertThat(markiert()).as("nicht neu geladen").isTrue();
    }

    // ------------------------------------------------------------ Fehlerliste, Fokus

    @Test
    void fehlerlisteErgaenztNurGeaenderteEintraegeUndHaeltDenFokus() {
        List<Long> ids = gaeste("kaputt1@x.ch", "kaputt2@x.ch", "anna@x.ch");
        starten();
        oeffnen();
        assertThat(seite.locator("#versand-fehler")).isHidden();

        versand.sendeOffene();
        laden(INTERVALL);
        assertThat(seite.locator("#versand-fehler")).isVisible();
        assertThat(feld("fehlerTitel")).hasText("Fehlgeschlagen (2)");
        assertThat(feld("fehler")).hasText("2 fehlgeschlagen");
        List<Long> auftraege = jdbc.queryForList(
                "SELECT id FROM mail_auftrag WHERE status = 'FEHLGESCHLAGEN' ORDER BY id", Long.class);
        Locator erster = eintrag(auftraege.get(0));
        Locator zweiter = eintrag(auftraege.get(1));
        assertThat(seite.locator("#versand-fehler-liste > li")).hasCount(2);
        assertThat(seite.locator("#versand-fehler-liste > li").first())
                .hasAttribute("data-auftrag", auftraege.get(0).toString());
        assertThat(teil(erster, "name")).hasText("Gast1 Muster");
        assertThat(teil(erster, "email")).hasText("kaputt1@x.ch");
        assertThat(teil(erster, "korrigieren"))
                .hasAttribute("href", "/produktion/admin/gaeste/" + ids.get(0) + "?zurueck=versand");
        assertThat(teil(erster, "korrigieren")).hasAttribute("aria-describedby", "fehler-" + auftraege.get(0));
        assertThat(teil(erster, "erneut")).hasAttribute("action",
                "/produktion/admin/versand/auftrag/" + auftraege.get(0) + "/erneut-senden");
        assertThat(seite.locator("#fehler-" + auftraege.get(0))).hasCount(1);

        // Geaendert wird nur der erste Eintrag: Fokus bleibt auf demselben Knopf, der zweite wird nicht ersetzt.
        teil(erster, "senden").focus();
        zweiter.evaluate("e => { e.probe = true; }");
        jdbc.update("UPDATE konto SET email = 'karl@x.ch' WHERE email = 'kaputt1@x.ch'");
        laden(INTERVALL);
        assertThat(teil(erster, "email")).hasText("karl@x.ch");
        assertThat(teil(erster, "senden")).isFocused();
        assertThat(zweiter.evaluate("e => e.probe === true")).isEqualTo(true);

        // Gesperrt: "Erneut senden" faellt weg, der Fokus geht auf den Titel der Liste.
        gaeste.sperren(ids.get(0));
        laden(INTERVALL);
        assertThat(teil(erster, "erneut")).hasCount(0);
        assertThat(teil(erster, "korrigieren")).isVisible();
        assertThat(feld("fehlerTitel")).isFocused();

        // Geloescht: gar keine Aktionen mehr. Ohne Fokus in der Liste bleibt er, wo er ist.
        feld("abbrechen").focus();
        gaeste.loeschen(ids.get(0));
        laden(INTERVALL);
        assertThat(teil(erster, "name")).hasText("Gelöschter Gast");
        assertThat(teil(erster, "aktionen")).hasCount(0);
        assertThat(feld("abbrechen")).isFocused();

        // Entfernte Eintraege: Fokus auf den Titel, nach dem letzten auf die Standzeile.
        teil(zweiter, "senden").focus();
        erledigt(auftraege.get(0));
        laden(INTERVALL);
        assertThat(erster).hasCount(0);
        assertThat(teil(zweiter, "senden")).isFocused();
        erledigt(auftraege.get(1));
        laden(INTERVALL);
        assertThat(seite.locator("#versand-fehler")).isHidden();
        assertThat(seite.locator("#versand-stand")).isFocused();
    }

    @Test
    void entfernterEintragGibtDenFokusAnDenTitel() {
        gaeste("kaputt1@x.ch", "kaputt2@x.ch", "anna@x.ch");
        starten();
        versand.sendeOffene();
        oeffnen();
        List<Long> auftraege = jdbc.queryForList(
                "SELECT id FROM mail_auftrag WHERE status = 'FEHLGESCHLAGEN' ORDER BY id", Long.class);
        teil(eintrag(auftraege.get(0)), "korrigieren").focus();
        erledigt(auftraege.get(0));
        laden(INTERVALL);
        assertThat(feld("fehlerTitel")).hasText("Fehlgeschlagen (1)");
        assertThat(feld("fehlerTitel")).isFocused();
    }

    // -------------------------------------------------------------------- Hilfen

    private String basis() {
        return "http://127.0.0.1:" + port + "/produktion";
    }

    /** Oeffnet die Fortschrittsseite als Admin im eigenen Kontext, die Uhr der Seite steht. */
    private void oeffnen() {
        seite = chromium.handy();
        Chromium.anmelden(seite, basis(), Testdaten.ADMIN_EMAIL, Testdaten.ADMIN_PASSWORT);
        assertThat(seite).hasURL(basis() + "/admin");
        Chromium.stelleUhr(seite, MORGEN);
        abfragen.set(0);
        seite.onRequest(anfrage -> {
            if (API.matcher(anfrage.url()).find()) {
                abfragen.incrementAndGet();
            }
        });
        seite.navigate(basis() + "/admin/versand");
    }

    /** Stellt die Uhr der Seite vor und wartet auf die Abfrage, die dabei faellig wird. */
    private void laden(int millis) {
        // Mit Zeitlimit, anders als Response.finished(): Liest das Skript die Antwort nicht, schlaegt der Test fehl.
        seite.waitForRequestFinished(new Page.WaitForRequestFinishedOptions()
                .setPredicate(anfrage -> API.matcher(anfrage.url()).find()), () -> seite.clock().runFor(millis));
        // Das Skript verarbeitet die Antwort erst nach diesem Ereignis und plant dann die naechste Abfrage.
        seite.waitForTimeout(100);
    }

    /** Beantwortet nur die naechste Abfrage anders; zaehlt mit. */
    private AtomicInteger antworteEinmal(Consumer<Route> antwort) {
        AtomicInteger anzahl = new AtomicInteger();
        seite.route(API, route -> {
            antwort.accept(route);
            anzahl.incrementAndGet();
        }, new Page.RouteOptions().setTimes(1));
        return anzahl;
    }

    private void markiere() {
        seite.evaluate("() => { window.probe = true; }");
    }

    private boolean markiert() {
        try {
            return Boolean.TRUE.equals(seite.evaluate("() => window.probe === true"));
        } catch (com.microsoft.playwright.PlaywrightException e) {
            return true; // mitten im Neuladen
        }
    }

    private Locator feld(String name) {
        return seite.locator("[data-feld=" + name + "]");
    }

    private Locator kachel(int nummer) {
        return seite.locator(".admin-etappe").nth(nummer - 1);
    }

    private Locator eintrag(long auftrag) {
        return seite.locator("#versand-fehler-liste > li[data-auftrag='" + auftrag + "']");
    }

    private static Locator teil(Locator eintrag, String name) {
        return eintrag.locator("[data-teil=" + name + "]");
    }

    private void erledigt(long auftrag) {
        jdbc.update("UPDATE mail_auftrag SET status = 'GESENDET' WHERE id = ?", auftrag);
    }

    private long laufId() {
        return jdbc.queryForObject("SELECT MAX(id) FROM mail_lauf", Long.class);
    }

    private void starten() {
        sammelversand.starten(SammelAuswahl.EINLADUNGEN,
                sammelversand.vorschau(SammelAuswahl.EINLADUNGEN, Optional.empty()).stand());
    }

    private List<Long> gaeste(String... adressen) {
        List<Long> ids = new ArrayList<>();
        for (String adresse : adressen) {
            ids.add(gaeste.erfassen(new GastDaten("Muster", "Gast" + (ids.size() + 1), adresse,
                    Set.of(Rolle.HOCHZEIT), Sprache.DE)).id());
        }
        return ids;
    }
}
