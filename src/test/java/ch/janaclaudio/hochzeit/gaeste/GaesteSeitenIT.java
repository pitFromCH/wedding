package ch.janaclaudio.hochzeit.gaeste;

import static ch.janaclaudio.hochzeit.common.Browser.csrf;
import static ch.janaclaudio.hochzeit.common.Browser.ort;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ch.janaclaudio.hochzeit.common.Browser;
import ch.janaclaudio.hochzeit.gaeste.service.ImportDateiLeser;
import ch.janaclaudio.hochzeit.testbasis.Importdateien;
import ch.janaclaudio.hochzeit.testbasis.MariaDbKontext;
import ch.janaclaudio.hochzeit.testbasis.Testdaten;
import java.io.IOException;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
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
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.RequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/**
 * Gaeste-Seiten ueber echtes HTTP unter {@code /produktion} (Story 2.1): Empty State, Formular mit
 * Fehlern und Flash, Bearbeiten mit Konflikt, Liste mit Filter/Suche/Sortierung, Sidebar-Zahl, 404
 * und Session-Ende nach Rollenaenderung. Story 2.2: Sperren, Reaktivieren und Loeschen mit
 * Bestaetigungsseite, Chip, Tab-Zahl und Session-Ende nach dem Sperren. Story 2.3: Import mit
 * Vorschau in der Session (Multipart ueber MockMvc, ohne Kontextpfad), Filter, deaktiviertem Knopf,
 * Flash und Redirects; ueber echtes HTTP der Ablauf mit CSRF im Multipart-Formular und die
 * 1-MB-Grenze der Multipart-Konfiguration.
 */
@SpringBootTest(
        webEnvironment = WebEnvironment.RANDOM_PORT,
        properties = {
                "server.servlet.context-path=/produktion",
                Testdaten.ADMIN_EMAIL_PROPERTY,
                Testdaten.ADMIN_PASSWORT_PROPERTY})
@Import(MariaDbKontext.class)
@AutoConfigureMockMvc
@ExtendWith(OutputCaptureExtension.class)
class GaesteSeitenIT {

    private static final String KONTEXT = "/produktion";
    /** Import-Pfad fuer MockMvc (ohne Kontextpfad). */
    private static final String IMPORT = "/admin/gaeste/import";
    private static final String VORSCHAU_ATTRIBUT = "ch.janaclaudio.hochzeit.gaeste.web.GaesteImportController.vorschau";
    private static final Pattern VERSION = Pattern.compile("name=\"(haushaltVersion|kontoVersion)\" value=\"(\\d+)\"");
    private static final Pattern BEARBEITEN = Pattern.compile("href=\"/produktion/admin/gaeste/(\\d+)\"");

    @Value("${local.server.port}")
    private int port;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private PasswordEncoder passwortEncoder;

    @Autowired
    private MockMvc mvc;

    private Browser admin;

    @BeforeEach
    void anmelden() throws Exception {
        Testdaten.leereGaeste(jdbc);
        admin = login(Testdaten.ADMIN_EMAIL, Testdaten.ADMIN_PASSWORT);
    }

    // -------------------------------------------------------------- Liste leer

    @Test
    void leereListeZeigtEmptyStateUndSidebarNull() throws Exception {
        HttpResponse<String> liste = admin.get("/admin/gaeste");

        assertThat(liste.statusCode()).isEqualTo(200);
        assertThat(liste.body())
                .contains("<title>Gäste · Jana &amp; Claudio · Admin</title>")
                .contains("<h1 class=\"admin-seitentitel\">Gäste</h1>")
                .contains("Noch keine Gäste. Importiere deine Gästeliste oder erfasse einen Gast.")
                .contains("href=\"/produktion/admin/gaeste/neu\">+ Gast</a>")
                .contains("<span class=\"badge admin-zahl\">0</span>")
                .doesNotContain("nav-tabs", "??");
        // Die Zahl steht auf allen Admin-Seiten.
        assertThat(admin.get("/admin/fotos").body()).contains("<span class=\"badge admin-zahl\">0</span>");
    }

    // --------------------------------------------------------------- Erfassen

    @Test
    void gastErfassenMitFlashUndSidebarZahl(CapturedOutput ausgabe) throws Exception {
        HttpResponse<String> formular = admin.get("/admin/gaeste/neu");
        assertThat(formular.statusCode()).isEqualTo(200);
        assertThat(formular.body())
                .contains("<title>Gast erfassen · Jana &amp; Claudio · Admin</title>")
                .contains("action=\"/produktion/admin/gaeste/neu\"")
                .contains("Ja, voller Zugriff auf alles")
                .contains("<option value=\"DE\" selected=\"selected\">Deutsch</option>")
                .doesNotContain("haushaltVersion", "??");

        HttpResponse<String> antwort = admin.post("/admin/gaeste/neu", gast(csrf(formular), "Muster", "Anna",
                "Anna.Muster@Example.ch", "FR", "APERO", "HOCHZEIT"));
        assertThat(antwort.statusCode()).isEqualTo(302);
        assertThat(ort(antwort)).isEqualTo(KONTEXT + "/admin/gaeste");

        String liste = admin.get("/admin/gaeste").body();
        assertThat(liste)
                .contains("Gast Anna Muster erfasst.")
                .contains("role=\"status\"")
                .containsPattern("<td class=\"admin-haushalt\">\\s*<a href=\"/produktion/admin/gaeste/\\d+\">Muster Anna</a>")
                .contains("<td>anna.muster@example.ch</td>")
                .contains("<td>FR</td>")
                .containsPattern(rolle("Apéro", "A"))
                .containsPattern(rolle("Hochzeit", "H"))
                .contains("<span class=\"badge admin-chip\">Nicht eingeladen</span>")
                .contains("aria-label=\"Aktionen für Muster Anna\"")
                .contains(">Bearbeiten</a>")
                .contains("<span class=\"badge admin-zahl\">1</span>")
                .doesNotContain(Testdaten.ADMIN_EMAIL, "??");
        assertThat(admin.get("/admin/gaeste").body()).as("Flash nur einmal").doesNotContain("erfasst.");
        assertThat(ausgabe.getAll()).doesNotContainIgnoringCase("anna.muster@example.ch");
    }

    @Test
    void fehlerBehaltenEingabenUndSpeichernNichts() throws Exception {
        HttpResponse<String> formular = admin.get("/admin/gaeste/neu");

        HttpResponse<String> antwort = admin.post("/admin/gaeste/neu",
                gast(csrf(formular), " ", "Anna", "abc", "IT"));

        assertThat(antwort.statusCode()).isEqualTo(200);
        assertThat(antwort.body())
                .contains("Bitte prüfe deine Eingaben:")
                .contains("<a href=\"#name\">Gib einen Namen ein.</a>")
                .contains("<a href=\"#email\">Gib eine gültige E-Mail-Adresse ein.</a>")
                .contains("<a href=\"#rollen\">Wähle mindestens eine Rolle.</a>")
                .contains("id=\"name-fehler\"")
                .contains("aria-invalid=\"true\"")
                .contains("value=\"Anna\"")
                .contains("value=\"abc\"")
                .contains("<option value=\"IT\" selected=\"selected\">Italienisch</option>")
                .doesNotContain("??");
        assertThat(anzahlHaushalte()).isZero();

        // Manipulierte Werte: unbekannte Sprache und Rolle als Feldfehler, ohne technische Meldung.
        HttpResponse<String> manipuliert = admin.post("/admin/gaeste/neu",
                gast(csrf(formular), "Muster", "Anna", "anna@x.ch", "XX", "BRUNCH"));
        assertThat(manipuliert.statusCode()).isEqualTo(200);
        assertThat(manipuliert.body()).contains("Dieser Wert ist ungültig.").doesNotContain("Failed to convert");
        assertThat(anzahlHaushalte()).isZero();
    }

    @Test
    void doppelteEmailIstFeldfehler() throws Exception {
        erfasse("Muster", "Anna", "anna@x.ch", "APERO");

        HttpResponse<String> antwort = admin.post("/admin/gaeste/neu",
                gast(csrf(admin.get("/admin/gaeste/neu")), "Andere", "Anna", "ANNA@X.CH", "DE", "APERO"));
        assertThat(antwort.statusCode()).isEqualTo(200);
        assertThat(antwort.body())
                .contains("<a href=\"#email\">Diese E-Mail-Adresse ist schon vergeben.</a>")
                .contains("value=\"Andere\"")
                .contains("value=\"ANNA@X.CH\"");

        HttpResponse<String> adminEmail = admin.post("/admin/gaeste/neu",
                gast(csrf(admin.get("/admin/gaeste/neu")), "Admin", "Peter", "Admin@Example.ch", "DE", "APERO"));
        assertThat(adminEmail.body()).contains("Diese E-Mail-Adresse ist schon vergeben.");
        assertThat(anzahlHaushalte()).isEqualTo(1);
    }

    @Test
    void administratorNurMitBestaetigung() throws Exception {
        String token = csrf(admin.get("/admin/gaeste/neu"));

        HttpResponse<String> ohne = admin.post("/admin/gaeste/neu",
                gast(token, "Muster", "Anna", "anna@x.ch", "DE", "HOCHZEIT", "ADMINISTRATOR"));
        assertThat(ohne.statusCode()).isEqualTo(200);
        assertThat(ohne.body())
                .contains("<a href=\"#adminBestaetigt\">Bestätige den vollen Zugriff, um die Rolle Administrator zu vergeben.</a>")
                .contains("value=\"Muster\"");
        assertThat(anzahlHaushalte()).isZero();

        List<Map.Entry<String, String>> mit = gast(token, "Muster", "Anna", "anna@x.ch", "DE", "HOCHZEIT",
                "ADMINISTRATOR");
        mit.add(Map.entry("adminBestaetigt", "true"));
        HttpResponse<String> bestaetigt = admin.post("/admin/gaeste/neu", mit);
        assertThat(bestaetigt.statusCode()).isEqualTo(302);
        assertThat(admin.get("/admin/gaeste").body()).containsPattern(rolle("Administrator", "AD"));

        // Bestehende Vergabe: Bearbeiten ohne erneute Bestaetigung.
        long id = ersteId();
        HttpResponse<String> bearbeiten = admin.get("/admin/gaeste/" + id);
        HttpResponse<String> gespeichert = admin.post("/admin/gaeste/" + id, mitVersionen(bearbeiten,
                gast(csrf(bearbeiten), "Muster", "Anna", "anna@x.ch", "DE", "HOCHZEIT", "ADMINISTRATOR")));
        assertThat(gespeichert.statusCode()).isEqualTo(302);
    }

    // -------------------------------------------------------------- Bearbeiten

    @Test
    void bearbeitenUndKonflikt() throws Exception {
        erfasse("Muster", "Anna", "anna@x.ch", "APERO");
        long id = ersteId();

        HttpResponse<String> formular = admin.get("/admin/gaeste/" + id);
        assertThat(formular.statusCode()).isEqualTo(200);
        assertThat(formular.body())
                .contains("<title>Gast bearbeiten · Jana &amp; Claudio · Admin</title>")
                .contains("action=\"/produktion/admin/gaeste/" + id + "\"")
                .contains("value=\"Muster\"", "value=\"anna@x.ch\"")
                .contains("name=\"haushaltVersion\"", "name=\"kontoVersion\"")
                .containsPattern("id=\"rolle-APERO\"\\s+value=\"APERO\"\\s+checked=\"checked\"");

        HttpResponse<String> gespeichert = admin.post("/admin/gaeste/" + id, mitVersionen(formular,
                gast(csrf(formular), "Muster-Meier", "Anna", "anna@x.ch", "EN", "APERO", "FERIEN")));
        assertThat(gespeichert.statusCode()).isEqualTo(302);
        String liste = admin.get("/admin/gaeste").body();
        assertThat(liste)
                .contains("Gast Anna Muster-Meier gespeichert.")
                .contains("Muster-Meier Anna")
                .contains("<td>EN</td>")
                .containsPattern(rolle("Ferien", "F"));

        // Dasselbe alte Formular noch einmal: veraltete Versionen, nichts wird gespeichert.
        HttpResponse<String> konflikt = admin.post("/admin/gaeste/" + id, mitVersionen(formular,
                gast(csrf(formular), "Alt", "Anna", "anna@x.ch", "DE", "APERO")));
        assertThat(konflikt.statusCode()).isEqualTo(200);
        assertThat(konflikt.body())
                .contains("Jemand hat diesen Gast inzwischen geändert. Lade die Seite neu.")
                .contains("value=\"Alt\"");
        assertThat(jdbc.queryForObject("SELECT name FROM haushalt WHERE id = ?", String.class, id))
                .isEqualTo("Muster-Meier");

        // Ohne Versionen gilt das Formular ebenfalls als veraltet.
        HttpResponse<String> ohneVersion = admin.post("/admin/gaeste/" + id,
                gast(csrf(formular), "Alt", "Anna", "anna@x.ch", "DE", "APERO"));
        assertThat(ohneVersion.body()).contains("Lade die Seite neu.");
    }

    @Test
    void unbekannteIdGibt404() throws Exception {
        assertThat(admin.get("/admin/gaeste/999999").statusCode()).isEqualTo(404);
        String token = csrf(admin.get("/admin/gaeste/neu"));
        HttpResponse<String> post = admin.post("/admin/gaeste/999999",
                gast(token, "Muster", "Anna", "anna@x.ch", "DE", "APERO"));
        assertThat(post.statusCode()).isEqualTo(404);
        assertThat(admin.get("/admin/gaeste/abc").statusCode()).isEqualTo(404);
    }

    // ------------------------------------------------- Filter, Suche, Sortierung

    @Test
    void filterSucheUndSortierung() throws Exception {
        erfasse("Muster", "Anna", "zora@x.ch", "APERO");
        erfasse("Beispiel", "Beat", "beat@x.ch", "HOCHZEIT");

        String standard = admin.get("/admin/gaeste").body();
        assertThat(standard)
                .contains("aria-sort=\"ascending\"")
                .doesNotContain("aria-sort=\"descending\"")
                .containsSubsequence("Beispiel Beat", "Muster Anna")
                .contains("href=\"/produktion/admin/gaeste?sort=haushalt&amp;richtung=ab\"")
                .contains("href=\"/produktion/admin/gaeste?filter=nicht-eingeladen\"")
                .containsPattern("Alle</span>\\s*<span class=\"badge admin-zahl\">2</span>")
                .containsPattern("Nicht eingeladen</span>\\s*<span class=\"badge admin-zahl\">2</span>")
                .containsPattern("Link offen</span>\\s*<span class=\"badge admin-zahl\">0</span>")
                .containsPattern("Gesperrt</span>\\s*<span class=\"badge admin-zahl\">0</span>")
                .containsSubsequence("?filter=nicht-eingeladen\"", "?filter=link-offen\"", "?filter=gesperrt\"")
                .contains("▲");

        String absteigend = admin.get("/admin/gaeste?sort=haushalt&richtung=ab").body();
        assertThat(absteigend).contains("aria-sort=\"descending\"", "▼").containsSubsequence("Muster Anna", "Beispiel Beat");
        assertThat(admin.get("/admin/gaeste?sort=email").body()).containsSubsequence("beat@x.ch", "zora@x.ch");

        String gesucht = admin.get("/admin/gaeste?filter=nicht-eingeladen&q=MUS").body();
        assertThat(gesucht)
                .contains("Muster Anna")
                .doesNotContain("Beispiel Beat")
                .contains("value=\"MUS\"")
                .contains("href=\"/produktion/admin/gaeste?q=MUS\"")
                .containsPattern("class=\"nav-link active\"[^>]*href=\"/produktion/admin/gaeste\\?filter=nicht-eingeladen&amp;q=MUS\"")
                .containsPattern("Alle</span>\\s*<span class=\"badge admin-zahl\">2</span>");

        String gesperrt = admin.get("/admin/gaeste?filter=gesperrt").body();
        assertThat(gesperrt)
                .contains("Keine Haushalte in diesem Filter.")
                .contains("href=\"/produktion/admin/gaeste\">Filter zurücksetzen</a>")
                .doesNotContain("<tbody>");

        String ungueltig = admin.get("/admin/gaeste?filter=quatsch&sort=quatsch&richtung=quatsch").body();
        assertThat(ungueltig).contains("aria-sort=\"ascending\"").containsSubsequence("Beispiel Beat", "Muster Anna");
    }

    // ---------------------------------------------------------- Sessions

    @Test
    void rollenaenderungBeendetSessionsDesGasts() throws Exception {
        erfasse("Muster", "Anna", "anna@x.ch", "APERO");
        long id = ersteId();
        jdbc.update("UPDATE konto SET passwort_hash = ? WHERE email = 'anna@x.ch'",
                passwortEncoder.encode("Gast-Passwort-1"));
        Browser gast = login("anna@x.ch", "Gast-Passwort-1");
        assertThat(gast.get("/").body()).contains("action=\"/produktion/logout\"");

        // Nur Name geaendert: Session bleibt.
        speichere(id, "Muster-Neu", "APERO");
        assertThat(gast.get("/").statusCode()).isEqualTo(200);
        assertThat(gast.get("/").body()).contains("action=\"/produktion/logout\"");

        // Rollen geaendert: Session beendet, naechster Aufruf fuehrt zum Login.
        speichere(id, "Muster-Neu", "APERO", "HOCHZEIT");
        HttpResponse<String> danach = gast.get("/");
        assertThat(danach.statusCode()).isEqualTo(302);
        assertThat(ort(danach)).isEqualTo(KONTEXT + "/login");
        assertThat(admin.get("/admin/gaeste").statusCode()).as("Admin-Session bleibt").isEqualTo(200);
    }

    @Test
    void emailUndRollenInEinemSpeichernBeendenSessionsDesGasts() throws Exception {
        erfasse("Muster", "Anna", "anna@x.ch", "APERO");
        long id = ersteId();
        jdbc.update("UPDATE konto SET passwort_hash = ? WHERE email = 'anna@x.ch'",
                passwortEncoder.encode("Gast-Passwort-1"));
        Browser gast = login("anna@x.ch", "Gast-Passwort-1");
        assertThat(gast.get("/").body()).contains("action=\"/produktion/logout\"");

        HttpResponse<String> formular = admin.get("/admin/gaeste/" + id);
        HttpResponse<String> antwort = admin.post("/admin/gaeste/" + id, mitVersionen(formular,
                gast(csrf(formular), "Muster", "Anna", "anna.neu@x.ch", "DE", "APERO", "HOCHZEIT")));
        assertThat(antwort.statusCode()).isEqualTo(302);

        HttpResponse<String> danach = gast.get("/");
        assertThat(danach.statusCode()).isEqualTo(302);
        assertThat(ort(danach)).isEqualTo(KONTEXT + "/login");
        assertThat(admin.get("/admin/gaeste").statusCode()).as("Admin-Session bleibt").isEqualTo(200);
    }

    @Test
    void suchbegriffMitPlusWirdInLinksKodiert() throws Exception {
        erfasse("Muster", "Anna", "anna+test@x.ch", "APERO");

        String seite = admin.get("/admin/gaeste?q=anna%2Btest").body();
        assertThat(seite)
                .contains("value=\"anna+test\"")
                .contains("href=\"/produktion/admin/gaeste?filter=nicht-eingeladen&amp;q=anna%2Btest\"")
                .doesNotContain("q=anna+test");
        // Der kodierte Link findet den Gast wieder (kein Leerzeichen statt "+").
        assertThat(admin.get("/admin/gaeste?filter=nicht-eingeladen&q=anna%2Btest").body()).contains("Muster Anna");
    }

    // ---------------------------------------- Sperren, Reaktivieren, Loeschen

    @Test
    void sperrenUndReaktivierenMitBestaetigung() throws Exception {
        erfasse("Muster", "Anna", "anna@x.ch", "APERO");
        long id = ersteId();

        String liste = admin.get("/admin/gaeste").body();
        assertThat(liste)
                .contains("href=\"/produktion/admin/gaeste/" + id + "/sperren\">Sperren</a>")
                .doesNotContain(">Reaktivieren</a>")
                .containsSubsequence(">Bearbeiten</a>", ">Sperren</a>", "<div class=\"dropdown-divider\"></div>",
                        "class=\"dropdown-item text-danger\"")
                .containsPattern("class=\"dropdown-item text-danger\"\\s+href=\"/produktion/admin/gaeste/" + id
                        + "/loeschen\">Löschen</a>");

        HttpResponse<String> frage = admin.get("/admin/gaeste/" + id + "/sperren");
        assertThat(frage.statusCode()).isEqualTo(200);
        assertThat(frage.body())
                .contains("<title>Anna Muster sperren? · Jana &amp; Claudio · Admin</title>")
                .contains("id=\"bestaetigung-titel\">Anna Muster sperren?</h1>")
                .contains("Anna Muster kann sich nicht mehr anmelden, bis du das Konto reaktivierst.")
                .contains("<strong>Muster Anna</strong>")
                .contains("action=\"/produktion/admin/gaeste/" + id + "/sperren\"")
                .containsPattern("<a class=\"btn\" href=\"/produktion/admin/gaeste\" autofocus[^>]*>Abbrechen</a>")
                .containsSubsequence(">Abbrechen</a>", "type=\"submit\"", ">Sperren</button>")
                .contains("btn-primary")
                .doesNotContain("btn-danger", "??");
        assertThat(kontoGesperrt()).as("GET aendert nichts").isFalse();

        HttpResponse<String> gesperrt = admin.post("/admin/gaeste/" + id + "/sperren",
                List.of(Map.entry("_csrf", csrf(frage))));
        assertThat(gesperrt.statusCode()).isEqualTo(302);
        assertThat(ort(gesperrt)).isEqualTo(KONTEXT + "/admin/gaeste");
        assertThat(kontoGesperrt()).isTrue();

        String danach = admin.get("/admin/gaeste").body();
        assertThat(danach)
                .contains("Gast Anna Muster gesperrt.")
                .contains("<span class=\"badge admin-chip admin-chip--gesperrt\">Gesperrt</span>")
                .doesNotContain("<span class=\"badge admin-chip\">Nicht eingeladen</span>")
                .containsPattern("Gesperrt</span>\\s*<span class=\"badge admin-zahl\">1</span>")
                .contains("href=\"/produktion/admin/gaeste/" + id + "/reaktivieren\">Reaktivieren</a>")
                .doesNotContain(">Sperren</a>");
        assertThat(admin.get("/admin/gaeste?filter=gesperrt").body()).contains("Muster Anna");

        // Doppelt sperren: bleibt gesperrt, Flash wie sonst.
        HttpResponse<String> nochmal = admin.post("/admin/gaeste/" + id + "/sperren",
                List.of(Map.entry("_csrf", csrf(frage))));
        assertThat(nochmal.statusCode()).isEqualTo(302);
        assertThat(admin.get("/admin/gaeste").body()).contains("Gast Anna Muster gesperrt.");

        jdbc.update("UPDATE konto SET fehlversuche = 4 WHERE email = 'anna@x.ch'");
        HttpResponse<String> reaktivieren = admin.get("/admin/gaeste/" + id + "/reaktivieren");
        assertThat(reaktivieren.body())
                .contains("Anna Muster reaktivieren?")
                .contains(">Reaktivieren</button>");
        assertThat(admin.post("/admin/gaeste/" + id + "/reaktivieren",
                List.of(Map.entry("_csrf", csrf(reaktivieren)))).statusCode()).isEqualTo(302);
        assertThat(kontoGesperrt()).isFalse();
        assertThat(jdbc.queryForObject("SELECT fehlversuche FROM konto WHERE email = 'anna@x.ch'", Integer.class))
                .isZero();
        assertThat(admin.get("/admin/gaeste").body())
                .contains("Gast Anna Muster reaktiviert.")
                .contains("<span class=\"badge admin-chip\">Nicht eingeladen</span>")
                .containsPattern("Gesperrt</span>\\s*<span class=\"badge admin-zahl\">0</span>");
    }

    @Test
    void loeschenMitBestaetigung(CapturedOutput ausgabe) throws Exception {
        erfasse("Muster", "Anna", "anna@x.ch", "APERO");
        erfasse("Beispiel", "Beat", "beat@x.ch", "APERO");
        admin.get("/admin/gaeste"); // beide Flash-Meldungen der Erfassung abholen
        long id = idVon("Muster Anna");

        HttpResponse<String> frage = admin.get("/admin/gaeste/" + id + "/loeschen");
        assertThat(frage.statusCode()).isEqualTo(200);
        assertThat(frage.body())
                .contains("Anna Muster löschen?</h1>")
                .contains("Haushalt und Konto werden endgültig gelöscht. Das lässt sich nicht rückgängig machen.")
                .contains("<strong>Muster Anna</strong>")
                .containsPattern("href=\"/produktion/admin/gaeste\" autofocus")
                .contains("admin-bestaetigung--gefahr")
                .containsPattern("class=\"btn btn-danger\"[^>]*>Endgültig löschen</button>")
                .doesNotContain("??");
        assertThat(anzahlHaushalte()).as("GET loescht nicht").isEqualTo(2);

        HttpResponse<String> geloescht = admin.post("/admin/gaeste/" + id + "/loeschen",
                List.of(Map.entry("_csrf", csrf(frage))));
        assertThat(geloescht.statusCode()).isEqualTo(302);
        assertThat(ort(geloescht)).isEqualTo(KONTEXT + "/admin/gaeste");

        String liste = admin.get("/admin/gaeste").body();
        assertThat(liste)
                .contains("Gast Anna Muster gelöscht.")
                .doesNotContain("Muster Anna")
                .contains("Beispiel Beat")
                .contains("<span class=\"badge admin-zahl\">1</span>");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM konto WHERE email = 'anna@x.ch'", Long.class)).isZero();
        assertThat(ausgabe.getAll()).doesNotContainIgnoringCase("anna@x.ch");

        // Zweites Loeschen derselben ID: 404.
        assertThat(admin.post("/admin/gaeste/" + id + "/loeschen", List.of(Map.entry("_csrf", csrf(frage))))
                .statusCode()).isEqualTo(404);
    }

    @Test
    void aktionenMitUnbekannterIdGeben404() throws Exception {
        String token = csrf(admin.get("/admin/gaeste/neu"));
        for (String aktion : List.of("sperren", "reaktivieren", "loeschen")) {
            assertThat(admin.get("/admin/gaeste/999999/" + aktion).statusCode()).as(aktion).isEqualTo(404);
            assertThat(admin.post("/admin/gaeste/999999/" + aktion, List.of(Map.entry("_csrf", token)))
                    .statusCode()).as(aktion).isEqualTo(404);
        }
    }

    @Test
    void aktionenOhneCsrfWerdenAbgewiesen() throws Exception {
        erfasse("Muster", "Anna", "anna@x.ch", "APERO");
        long id = ersteId();

        assertThat(admin.post("/admin/gaeste/" + id + "/sperren", List.of()).statusCode()).isEqualTo(403);
        assertThat(admin.post("/admin/gaeste/" + id + "/loeschen", List.of()).statusCode()).isEqualTo(403);
        assertThat(kontoGesperrt()).isFalse();
        assertThat(anzahlHaushalte()).isEqualTo(1);
    }

    @Test
    void sperrenBeendetSessionsUndVerhindertLogin() throws Exception {
        erfasse("Muster", "Anna", "anna@x.ch", "APERO");
        long id = ersteId();
        jdbc.update("UPDATE konto SET passwort_hash = ? WHERE email = 'anna@x.ch'",
                passwortEncoder.encode("Gast-Passwort-1"));
        Browser gast = login("anna@x.ch", "Gast-Passwort-1");
        assertThat(gast.get("/").body()).contains("action=\"/produktion/logout\"");

        HttpResponse<String> frage = admin.get("/admin/gaeste/" + id + "/sperren");
        assertThat(admin.post("/admin/gaeste/" + id + "/sperren", List.of(Map.entry("_csrf", csrf(frage))))
                .statusCode()).isEqualTo(302);

        HttpResponse<String> danach = gast.get("/");
        assertThat(danach.statusCode()).isEqualTo(302);
        assertThat(ort(danach)).isEqualTo(KONTEXT + "/login");
        assertThat(admin.get("/admin/gaeste").statusCode()).as("Admin-Session bleibt").isEqualTo(200);

        // Neuer Login schlaegt mit der Meldung "gesperrt" fehl (Story 3.4).
        Browser neu = Browser.http(port, KONTEXT);
        HttpResponse<String> antwort = neu.post("/login",
                Map.of("email", "anna@x.ch", "passwort", "Gast-Passwort-1", "_csrf", csrf(neu.get("/login"))));
        assertThat(antwort.statusCode()).isEqualTo(302);
        assertThat(ort(antwort)).isEqualTo(KONTEXT + "/login?gesperrt");
    }

    @Test
    void loeschenBeendetSessionsDesGasts() throws Exception {
        erfasse("Muster", "Anna", "anna@x.ch", "APERO");
        long id = ersteId();
        jdbc.update("UPDATE konto SET passwort_hash = ? WHERE email = 'anna@x.ch'",
                passwortEncoder.encode("Gast-Passwort-1"));
        Browser gast = login("anna@x.ch", "Gast-Passwort-1");
        assertThat(gast.get("/").body()).contains("action=\"/produktion/logout\"");

        HttpResponse<String> frage = admin.get("/admin/gaeste/" + id + "/loeschen");
        assertThat(admin.post("/admin/gaeste/" + id + "/loeschen", List.of(Map.entry("_csrf", csrf(frage))))
                .statusCode()).isEqualTo(302);

        HttpResponse<String> danach = gast.get("/");
        assertThat(danach.statusCode()).isEqualTo(302);
        assertThat(ort(danach)).isEqualTo(KONTEXT + "/login");
        assertThat(admin.get("/admin/gaeste").statusCode()).as("Admin-Session bleibt").isEqualTo(200);
    }

    // ----------------------------------------------------------------- Hilfen

    // ---------------------------------------------------------------- Import (Story 2.3)

    @Test
    void importSchritt1UndKnopfInDerListe() throws Exception {
        assertThat(admin.get("/admin/gaeste").body())
                .contains("href=\"/produktion/admin/gaeste/import\">Importieren</a>");

        mvc.perform(get(IMPORT).with(administrator()))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("<title>Gäste importieren · Jana &amp; Claudio · Admin</title>"),
                        containsString("enctype=\"multipart/form-data\""),
                        containsString("action=\"/admin/gaeste/import\""),
                        containsString("name=\"_csrf\""),
                        containsString("type=\"file\" id=\"datei\" name=\"datei\" accept=\".xlsx,.csv\""),
                        containsString("aria-current=\"step\""),
                        containsString("Datei wählen"),
                        containsString("Vorschau prüfen"),
                        containsString("Übernehmen"),
                        not(containsString("role=\"alert\"")),
                        not(containsString("??")))));
    }

    @Test
    void importCsvAusExcelVorschauUndUebernehmen(CapturedOutput ausgabe) throws Exception {
        MockHttpSession session = new MockHttpSession();

        mvc.perform(hochladen(session, "gaeste.csv", Importdateien.datei("excel-windows-1252.csv")))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl(IMPORT + "/vorschau"));
        assertThat(anzahlHaushalte()).as("vor dem Uebernehmen nichts gespeichert").isZero();

        String vorschau = mvc.perform(get(IMPORT + "/vorschau").session(session).with(administrator()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(vorschau)
                .contains("<title>Vorschau · Gäste importieren · Jana &amp; Claudio · Admin</title>")
                .contains("Datei: gaeste.csv")
                .containsPattern(kachel("3", "übernehmbar"))
                .containsPattern(kachel("0", "Fehler"))
                .containsPattern(kachel("2", "Deutsch"))
                .containsPattern(kachel("1", "Französisch"))
                .contains("<td>Müller</td>", "<td>Jürg</td>", "<td>Zoë</td>", "<td>Bärbel</td>")
                .containsPattern(rolle("Apéro", "A"))
                .contains("3 Gäste übernehmen")
                .contains("action=\"/admin/gaeste/import/uebernehmen\"")
                .contains("href=\"/admin/gaeste/import\">Zurück</a>")
                .doesNotContain("admin-importzeile--fehler", "disabled", "??");

        MvcResult uebernommen = mvc.perform(post(IMPORT + "/uebernehmen").session(session)
                        .with(administrator()).with(csrf()))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl("/admin/gaeste"))
                .andExpect(flash().attribute("meldung", "3 Gäste importiert, 0 übersprungen."))
                .andReturn();
        assertThat(session.getAttribute(VORSCHAU_ATTRIBUT)).isNull();
        assertThat(anzahlHaushalte()).isEqualTo(3);
        assertThat(jdbc.queryForList("SELECT DISTINCT einladungsstatus FROM haushalt", String.class))
                .containsExactly("NICHT_EINGELADEN");

        String liste = mvc.perform(get("/admin/gaeste").session(session).with(administrator())
                        .flashAttrs(uebernommen.getFlashMap()))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(liste)
                .contains("3 Gäste importiert, 0 übersprungen.")
                .contains("<span class=\"badge admin-zahl\">3</span>")
                .contains("Nicht eingeladen");
        assertThat(ausgabe.getAll()).doesNotContain("juerg.mueller", "Müller", "Géraud");

        // Ein zweites Uebernehmen (Doppelklick) findet keine Vorschau mehr.
        mvc.perform(post(IMPORT + "/uebernehmen").session(session).with(administrator()).with(csrf()))
                .andExpect(redirectedUrl(IMPORT));
        assertThat(anzahlHaushalte()).isEqualTo(3);

        // Zweiter Import derselben Datei: alle Adressen schon erfasst, Knopf deaktiviert.
        mvc.perform(hochladen(session, "gaeste.csv", Importdateien.datei("excel-windows-1252.csv")));
        String zweiter = mvc.perform(get(IMPORT + "/vorschau").session(session).with(administrator()))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(zweiter)
                .containsPattern(kachel("0", "übernehmbar"))
                .containsPattern(kachel("3", "Fehler"))
                .contains("E-Mail schon erfasst")
                .containsPattern("<button class=\"btn btn-primary\" type=\"submit\" disabled[^>]*>Keine gültigen Zeilen</button>")
                .doesNotContain("übernehmen</button>");
    }

    @Test
    void importXlsxGemischtMitFilterNurFehler() throws Exception {
        MockHttpSession session = new MockHttpSession();
        // Mit Spalte „Administrator“: wird ignoriert.
        byte[] mappe = Importdateien.xlsx(
                new String[] {"Name", "Vorname", "E-Mail", "Sprache", "Apéro", "Hochzeit", "Ferien", "Wunschliste",
                        "Administrator"},
                new String[] {"Muster", "Anna", "anna@example.ch", "DE", "x", "x", "", "", ""},
                new String[] {"Beispiel", "Ben", "ben@example.ch", "DE", "", "", "", "", "x"},
                new String[] {"Ohne", "Mail", "", "FR", "", "x", "", "", ""},
                new String[] {"Weiss", "Lea", "lea@example.ch", "fr", "", "x", "vielleicht", "", ""},
                new String[] {"Muster", "Andi", "ANNA@example.ch", "IT", "", "x", "", "", ""},
                new String[] {"Klein", "Kai", "kai@example.ch", "", "", "", "X", "", "x"});

        mvc.perform(hochladen(session, "Gäste.xlsx", mappe)).andExpect(redirectedUrl(IMPORT + "/vorschau"));

        String alle = mvc.perform(get(IMPORT + "/vorschau").session(session).with(administrator()))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(alle)
                .containsPattern(kachel("2", "übernehmbar"))
                .containsPattern(kachel("4", "Fehler"))
                .contains("admin-kachel--fehler")
                .contains("Rolle fehlt")
                .contains("E-Mail fehlt")
                .contains("Ferien: ‚vielleicht‘ unklar")
                .contains("E-Mail doppelt (Zeile 2)")
                .containsPattern(rolle("Ferien", "F"))
                .doesNotContain("aria-label=\"Administrator\"")
                .contains("2 Gäste übernehmen")
                .contains("<td class=\"admin-importzeile__nummer\">7</td>")
                .containsPattern("<a class=\"nav-link active\" href=\"/admin/gaeste/import/vorschau\"\\s+aria-current=\"page\">");
        assertThat(zaehle(alle, "admin-importzeile--fehler")).isEqualTo(4);

        String fehler = mvc.perform(get(IMPORT + "/vorschau").param("filter", "fehler").session(session)
                        .with(administrator()))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(fehler)
                .containsPattern("<a class=\"nav-link active\" href=\"/admin/gaeste/import/vorschau\\?filter=fehler\"\\s+aria-current=\"page\">")
                .doesNotContain("<td>Kai</td>")
                .contains("<td>Ben</td>")
                .contains("2 Gäste übernehmen");
        assertThat(zaehle(fehler, "admin-importzeile--fehler")).isEqualTo(4);

        mvc.perform(post(IMPORT + "/uebernehmen").session(session).with(administrator()).with(csrf()))
                .andExpect(flash().attribute("meldung", "2 Gäste importiert, 4 übersprungen."));
        assertThat(jdbc.queryForList("SELECT vorname FROM haushalt ORDER BY vorname", String.class))
                .containsExactly("Anna", "Kai");
        assertThat(jdbc.queryForList(
                "SELECT DISTINCT rolle FROM konto_rolle r JOIN haushalt h ON h.konto_id = r.konto_id", String.class)).containsExactlyInAnyOrder("APERO", "HOCHZEIT", "FERIEN");
    }

    @Test
    void importEinzahlUndNachtraeglichDoppelt() throws Exception {
        MockHttpSession session = new MockHttpSession();
        mvc.perform(hochladen(session, "a.csv", Importdateien.csv(Importdateien.KOPF,
                new String[] {"Muster", "Anna", "anna@x.ch", "DE", "", "x", "", ""},
                new String[] {"Beispiel", "Ben", "ben@x.ch", "DE", "", "x", "", ""},
                new String[] {"Ohne", "Rolle", "ohne@x.ch", "DE", "", "", "", ""})));
        assertThat(mvc.perform(get(IMPORT + "/vorschau").session(session).with(administrator()))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8))
                .contains("2 Gäste übernehmen")
                .contains("Rolle fehlt");

        erfasse("Beispiel", "Ben", "BEN@x.ch", "FERIEN");

        mvc.perform(post(IMPORT + "/uebernehmen").session(session).with(administrator()).with(csrf()))
                .andExpect(flash().attribute("meldung", "1 Gast importiert, 2 übersprungen."));
        assertThat(anzahlHaushalte()).isEqualTo(2);
    }

    @Test
    void importUnlesbareDateienFuehrenZuSchritt1() throws Exception {
        String lesemeldung = "Diese Datei können wir nicht lesen. Erlaubt sind .xlsx und .csv mit den Spalten "
                + "Name, Vorname, E-Mail, Sprache, Apéro, Hochzeit, Ferien und Wunschliste.";
        Map<String, byte[]> dateien = new LinkedHashMap<>();
        dateien.put("gaeste.pdf", "%PDF-1.4".getBytes(StandardCharsets.UTF_8));
        dateien.put("kaputt.xlsx", Importdateien.datei("kaputt.xlsx"));
        dateien.put("ohne-sprache.csv", Importdateien.datei("ohne-sprache.csv"));
        dateien.put("leer.csv", new byte[0]);
        dateien.put("nur-kopf.csv", Importdateien.datei("nur-kopf.csv"));
        dateien.put("altes-format.csv", Importdateien.datei("altes-format.csv"));

        for (Map.Entry<String, byte[]> datei : dateien.entrySet()) {
            MockHttpSession session = new MockHttpSession();
            MvcResult ergebnis = mvc.perform(hochladen(session, datei.getKey(), datei.getValue()))
                    .andExpect(status().isFound())
                    .andExpect(redirectedUrl(IMPORT))
                    .andExpect(flash().attribute("fehler", lesemeldung))
                    .andReturn();
            assertThat(session.getAttribute(VORSCHAU_ATTRIBUT)).as(datei.getKey()).isNull();
            mvc.perform(get(IMPORT).session(session).with(administrator()).flashAttrs(ergebnis.getFlashMap()))
                    .andExpect(content().string(allOf(containsString("role=\"alert\""),
                            containsString(lesemeldung), containsString("aria-invalid=\"true\""))));
        }

        // Ohne Datei-Teil
        mvc.perform(multipart(IMPORT).with(administrator()).with(csrf()))
                .andExpect(redirectedUrl(IMPORT))
                .andExpect(flash().attribute("fehler", lesemeldung));
        assertThat(anzahlHaushalte()).isZero();
    }

    @Test
    void importZuVieleZeilen() throws Exception {
        String[][] zeilen = new String[502][];
        zeilen[0] = Importdateien.KOPF;
        for (int i = 1; i < zeilen.length; i++) {
            zeilen[i] = new String[] {"Name", "Vorname", "gast" + i + "@x.ch", "DE", "", "x", "", ""};
        }
        mvc.perform(hochladen(new MockHttpSession(), "viele.csv", Importdateien.csv(zeilen)))
                .andExpect(redirectedUrl(IMPORT))
                .andExpect(flash().attribute("fehler",
                        "Diese Datei ist zu gross. Erlaubt sind höchstens 1 MB und 500 Zeilen."));
    }

    @Test
    void importOhneVorschauUndZurueck() throws Exception {
        MockHttpSession session = new MockHttpSession();
        mvc.perform(get(IMPORT + "/vorschau").session(session).with(administrator()))
                .andExpect(status().isFound()).andExpect(redirectedUrl(IMPORT));
        mvc.perform(post(IMPORT + "/uebernehmen").session(session).with(administrator()).with(csrf()))
                .andExpect(status().isFound()).andExpect(redirectedUrl(IMPORT))
                .andExpect(flash().attributeCount(0));

        mvc.perform(hochladen(session, "a.csv", Importdateien.csv(Importdateien.KOPF,
                new String[] {"Muster", "Anna", "anna@x.ch", "DE", "", "x", "", ""})));
        assertThat(session.getAttribute(VORSCHAU_ATTRIBUT)).isNotNull();

        // „Zurueck“ (Schritt 1) verwirft die Vorschau.
        mvc.perform(get(IMPORT).session(session).with(administrator())).andExpect(status().isOk());
        assertThat(session.getAttribute(VORSCHAU_ATTRIBUT)).isNull();
        mvc.perform(get(IMPORT + "/vorschau").session(session).with(administrator()))
                .andExpect(redirectedUrl(IMPORT));
        mvc.perform(post(IMPORT + "/uebernehmen").session(session).with(administrator()).with(csrf()))
                .andExpect(redirectedUrl(IMPORT));
        assertThat(anzahlHaushalte()).isZero();
    }

    @Test
    void importUeberHttpMitCsrfImFormular() throws Exception {
        HttpResponse<String> schritt1 = admin.get("/admin/gaeste/import");
        assertThat(schritt1.body()).contains("action=\"/produktion/admin/gaeste/import\"");

        HttpResponse<String> hochgeladen = admin.postDatei("/admin/gaeste/import", "datei", "gaeste.xlsx",
                Importdateien.xlsx(Importdateien.KOPF, new String[] {"Muster", "Anna", "anna@x.ch", "fr", "x", "", "", ""}),
                Map.of("_csrf", csrf(schritt1)));
        assertThat(hochgeladen.statusCode()).isEqualTo(302);
        assertThat(ort(hochgeladen)).isEqualTo(KONTEXT + "/admin/gaeste/import/vorschau");

        HttpResponse<String> vorschau = admin.get("/admin/gaeste/import/vorschau");
        assertThat(vorschau.body()).contains("1 Gast übernehmen").contains("<td>Anna</td>");
        HttpResponse<String> uebernommen = admin.post("/admin/gaeste/import/uebernehmen",
                Map.of("_csrf", csrf(vorschau)));
        assertThat(ort(uebernommen)).isEqualTo(KONTEXT + "/admin/gaeste");
        assertThat(admin.get("/admin/gaeste").body())
                .contains("1 Gast importiert, 0 übersprungen.")
                .contains("<span class=\"badge admin-zahl\">1</span>");
    }

    @Test
    void importUeberEinMegabyteFuehrtZuSchritt1() throws Exception {
        pruefeZuGross(ImportDateiLeser.MAX_BYTES + 1024);
    }

    /** Ueber {@code max-request-size} (2 MB): Tomcat liest den Rest (max-swallow-size) und antwortet mit 302. */
    @Test
    void importUeberZweiMegabyteFuehrtZuSchritt1() throws Exception {
        pruefeZuGross(3 * 1024 * 1024);
    }

    private void pruefeZuGross(int bytes) throws Exception {
        HttpResponse<String> schritt1 = admin.get("/admin/gaeste/import");
        byte[] gross = new byte[bytes];
        Arrays.fill(gross, (byte) '\n');

        HttpResponse<String> antwort = admin.postDatei("/admin/gaeste/import", "datei", "gross.csv", gross,
                Map.of("_csrf", csrf(schritt1)));

        assertThat(antwort.statusCode()).isEqualTo(302);
        assertThat(ort(antwort)).isEqualTo(KONTEXT + "/admin/gaeste/import");
        assertThat(admin.get("/admin/gaeste/import").body())
                .contains("Diese Datei ist zu gross. Erlaubt sind höchstens 1 MB und 500 Zeilen.");
        assertThat(anzahlHaushalte()).isZero();
    }

    private RequestBuilder hochladen(MockHttpSession session, String dateiname, byte[] inhalt) {
        return multipart(IMPORT)
                .file(new MockMultipartFile("datei", dateiname, "application/octet-stream", inhalt))
                .session(session)
                .with(administrator())
                .with(csrf());
    }

    private static RequestPostProcessor administrator() {
        return user(Testdaten.ADMIN_EMAIL).roles("ADMINISTRATOR");
    }

    /** Kachel mit Zahl und Text. */
    private static String kachel(String zahl, String text) {
        return "<span class=\"admin-kachel__zahl\">" + zahl + "</span>\\s*<span class=\"admin-kachel__text\">"
                + text + "</span>";
    }

    private static int zaehle(String text, String teil) {
        return text.split(Pattern.quote(teil), -1).length - 1;
    }

    private Browser login(String email, String passwort) throws IOException, InterruptedException {
        Browser browser = Browser.http(port, KONTEXT);
        HttpResponse<String> seite = browser.get("/login");
        HttpResponse<String> antwort = browser.post("/login",
                Map.of("email", email, "passwort", passwort, "_csrf", csrf(seite)));
        assertThat(antwort.statusCode()).isEqualTo(302);
        assertThat(ort(antwort)).doesNotContain("fehler");
        return browser;
    }

    private void erfasse(String name, String vorname, String email, String... rollen) throws Exception {
        HttpResponse<String> antwort = admin.post("/admin/gaeste/neu",
                gast(csrf(admin.get("/admin/gaeste/neu")), name, vorname, email, "DE", rollen));
        assertThat(antwort.statusCode()).isEqualTo(302);
    }

    private void speichere(long id, String name, String... rollen) throws Exception {
        HttpResponse<String> formular = admin.get("/admin/gaeste/" + id);
        HttpResponse<String> antwort = admin.post("/admin/gaeste/" + id, mitVersionen(formular,
                gast(csrf(formular), name, "Anna", "anna@x.ch", "DE", rollen)));
        assertThat(antwort.statusCode()).isEqualTo(302);
    }

    private long ersteId() throws Exception {
        Matcher m = BEARBEITEN.matcher(admin.get("/admin/gaeste").body());
        assertThat(m.find()).as("Bearbeiten-Link").isTrue();
        return Long.parseLong(m.group(1));
    }

    /** Rollen-Badge mit vollem Namen als {@code title} und {@code aria-label}. */
    private static String rolle(String name, String kurz) {
        return "title=\"" + name + "\"\\s+aria-label=\"" + name + "\">" + kurz + "</span>";
    }

    private long idVon(String haushalt) throws Exception {
        Matcher m = Pattern.compile("href=\"/produktion/admin/gaeste/(\\d+)\">" + Pattern.quote(haushalt) + "</a>")
                .matcher(admin.get("/admin/gaeste").body());
        assertThat(m.find()).as("Haushalt " + haushalt).isTrue();
        return Long.parseLong(m.group(1));
    }

    private boolean kontoGesperrt() {
        return jdbc.queryForObject("SELECT gesperrt FROM konto WHERE email = 'anna@x.ch'", Boolean.class);
    }

    private long anzahlHaushalte() {
        return jdbc.queryForObject("SELECT COUNT(*) FROM haushalt", Long.class);
    }

    private static List<Map.Entry<String, String>> gast(String token, String name, String vorname, String email,
            String sprache, String... rollen) {
        List<Map.Entry<String, String>> felder = new ArrayList<>(List.of(
                Map.entry("_csrf", token),
                Map.entry("name", name),
                Map.entry("vorname", vorname),
                Map.entry("email", email),
                Map.entry("sprache", sprache)));
        for (String rolle : rollen) {
            felder.add(Map.entry("rollen", rolle));
        }
        return felder;
    }

    /** Uebernimmt die versteckten Versionsfelder aus dem geladenen Formular. */
    private static List<Map.Entry<String, String>> mitVersionen(HttpResponse<String> formular,
            List<Map.Entry<String, String>> felder) {
        Matcher m = VERSION.matcher(formular.body());
        while (m.find()) {
            felder.add(Map.entry(m.group(1), m.group(2)));
        }
        return felder;
    }
}
