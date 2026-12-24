package ch.janaclaudio.hochzeit.dashboard;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ch.janaclaudio.hochzeit.testbasis.MariaDbKontext;
import ch.janaclaudio.hochzeit.testbasis.Testdaten;
import ch.janaclaudio.hochzeit.testbasis.UhrKontext;
import ch.janaclaudio.hochzeit.testbasis.UhrKontext.StellbareUhr;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Seite „Einstellungen“ mit Karte „Anmeldeschluss“ und Bestaetigungsseite (Story 5.1), Uhr auf dem 20.05.2027. */
@SpringBootTest(properties = {Testdaten.ADMIN_EMAIL_PROPERTY, Testdaten.ADMIN_PASSWORT_PROPERTY})
@AutoConfigureMockMvc
@Import({MariaDbKontext.class, UhrKontext.class})
class EinstellungenSeitenIT {

    private static final String SEITE = "/admin/einstellungen";
    private static final String SETZEN = SEITE + "/anmeldeschluss";
    private static final String KONFLIKT = "Jemand hat den Anmeldeschluss inzwischen geändert.";
    private static final Pattern STAND = Pattern.compile("<p id=\"anmeldeschluss-stand\">(.*?)</p>", Pattern.DOTALL);

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private StellbareUhr uhr;

    @BeforeEach
    void leer() {
        Testdaten.ohneAnmeldeschluss(jdbc);
        uhr.stelle(Instant.parse("2027-05-20T10:00:00Z"));
    }

    @Test
    void nochNichtGesetzt() throws Exception {
        String html = seite();
        assertThat(stand(html)).isEqualTo("noch nicht gesetzt");
        assertThat(html)
                .containsPattern("<input class=\"form-control\" type=\"date\"[^>]* min=\"2026-08-07\" max=\"2027-08-07\"")
                .contains("name=\"version\" value=\"0\"", "name=\"_csrf\"")
                .doesNotContain("is-invalid", "role=\"alert\"", "??");
    }

    @Test
    void setzenZeigtFlashDatumUndResttage() throws Exception {
        setzen("2027-05-31", "0", false).andExpect(status().isFound()).andExpect(redirectedUrl(SEITE))
                .andExpect(flash().attribute("meldung", "Anmeldeschluss gespeichert: Montag, 31. Mai 2027."));

        String nachher = html(mvc.perform(get(SEITE).with(user(Testdaten.ADMIN_EMAIL).roles("ADMINISTRATOR"))
                .flashAttr("meldung", "Anmeldeschluss gespeichert: Montag, 31. Mai 2027.")));
        assertThat(nachher).containsPattern("<div [^>]*role=\"status\"[^>]*>"
                + "Anmeldeschluss gespeichert: Montag, 31\\. Mai 2027\\.</div>");

        String html = seite();
        assertThat(stand(html)).isEqualTo("Montag, 31. Mai 2027 · noch 11 Tage");
        assertThat(html).contains("value=\"2027-05-31\"", "name=\"version\" value=\"1\"");

        uhr.stelle(Instant.parse("2027-05-30T10:00:00Z"));
        assertThat(stand(seite())).isEqualTo("Montag, 31. Mai 2027 · noch 1 Tag");
        uhr.stelle(Instant.parse("2027-05-31T21:59:59Z"));
        assertThat(stand(seite())).isEqualTo("Montag, 31. Mai 2027 · heute ist der letzte Tag");
        uhr.stelle(Instant.parse("2027-05-31T22:00:00Z"));
        assertThat(stand(seite())).isEqualTo("Montag, 31. Mai 2027 · vorbei");
    }

    @Test
    void vergangenesDatumErstNachBestaetigung() throws Exception {
        setzen("2027-05-31", "0", false).andExpect(status().isFound());

        String frage = html(setzen("2027-05-19", "1", false).andExpect(status().isOk()));
        assertThat(frage)
                .contains("Mittwoch, 19. Mai 2027", "Rückmeldungen werden sofort gesperrt.")
                .contains("name=\"datum\" value=\"2027-05-19\"", "name=\"version\" value=\"1\"",
                        "name=\"bestaetigt\" value=\"true\"", "name=\"_csrf\"",
                        "aria-describedby=\"bestaetigung-datum bestaetigung-folgen\"", "id=\"bestaetigung-datum\"")
                .containsPattern("<a class=\"btn\" href=\"/admin/einstellungen\" autofocus[^>]*>Abbrechen</a>")
                .doesNotContain("??");
        assertThat(stand(seite())).isEqualTo("Montag, 31. Mai 2027 · noch 11 Tage");

        setzen("2027-05-19", "1", true).andExpect(status().isFound()).andExpect(redirectedUrl(SEITE));
        assertThat(stand(seite())).isEqualTo("Mittwoch, 19. Mai 2027 · vorbei");
    }

    @Test
    void ungueltigeEingabeBleibtStehenUndSpeichertNichts() throws Exception {
        for (String eingabe : new String[] {"", "morgen", "2027-02-30", "31.05.2027"}) {
            pruefeFeldfehler(eingabe, "Gib ein gültiges Datum ein.");
        }
        for (String eingabe : new String[] {"2026-08-06", "2027-08-08", "0227-05-31"}) {
            pruefeFeldfehler(eingabe, "Wähle ein Datum vom 07.08.2026 bis zum 07.08.2027.");
        }
    }

    private void pruefeFeldfehler(String eingabe, String meldung) throws Exception {
        String html = html(setzen(eingabe, "0", true).andExpect(status().isOk()));
        assertThat(html).as(eingabe)
                .contains("id=\"datum-fehler\">" + meldung + "</div>", "is-invalid", "aria-invalid=\"true\"",
                        "name=\"version\" value=\"0\"")
                .containsPattern("type=\"date\"[^>]* value=\"" + Pattern.quote(eingabe) + "\"");
        assertThat(stand(html)).as(eingabe).isEqualTo("noch nicht gesetzt");
    }

    @Test
    void veralteteOderFehlendeVersionErgibtKonflikt() throws Exception {
        setzen("2027-05-31", "0", false).andExpect(status().isFound());

        for (String version : new String[] {"0", "", "abc"}) {
            // Auch ein vergangenes Datum: Der Konflikt kommt vor der Bestaetigung.
            for (String datum : new String[] {"2027-06-15", "2027-05-01"}) {
                String html = html(setzen(datum, version, false).andExpect(status().isOk()));
                assertThat(html).contains(KONFLIKT, "value=\"" + datum + "\"",
                        "href=\"/admin/einstellungen\">Einstellungen neu laden</a>",
                        // Weiterhin die gesendete Version, nicht die gespeicherte (1).
                        "name=\"version\" value=\"" + version + "\"");
                assertThat(stand(html)).isEqualTo("Montag, 31. Mai 2027 · noch 11 Tage");
            }
        }
        assertThat(html(setzen("2027-05-01", "0", true))).contains(KONFLIKT);
        assertThat(stand(seite())).isEqualTo("Montag, 31. Mai 2027 · noch 11 Tage");
    }

    @Test
    void gastUndFehlendesCsrfWerdenAbgewiesen() throws Exception {
        mvc.perform(anfrage("2027-05-31", "0", false).with(csrf())
                        .with(user("gast@example.ch").roles("APERO", "HOCHZEIT", "FERIEN", "WUNSCHLISTE")))
                .andExpect(status().isForbidden());
        mvc.perform(anfrage("2027-05-31", "0", false).with(user(Testdaten.ADMIN_EMAIL).roles("ADMINISTRATOR")))
                .andExpect(status().isForbidden());
        assertThat(stand(seite())).isEqualTo("noch nicht gesetzt");
    }

    // ------------------------------------------------------------- Hilfen

    private String seite() throws Exception {
        return html(mvc.perform(get(SEITE).with(user(Testdaten.ADMIN_EMAIL).roles("ADMINISTRATOR")))
                .andExpect(status().isOk()));
    }

    private ResultActions setzen(String datum, String version, boolean bestaetigt) throws Exception {
        return mvc.perform(anfrage(datum, version, bestaetigt).with(csrf())
                .with(user(Testdaten.ADMIN_EMAIL).roles("ADMINISTRATOR")));
    }

    private static MockHttpServletRequestBuilder anfrage(String datum, String version, boolean bestaetigt) {
        MockHttpServletRequestBuilder anfrage = post(SETZEN).param("datum", datum).param("version", version);
        return bestaetigt ? anfrage.param("bestaetigt", "true") : anfrage;
    }

    private static String html(ResultActions antwort) throws Exception {
        return antwort.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    /** Text der Statuszeile ohne Tags. */
    private static String stand(String html) {
        Matcher m = STAND.matcher(html);
        assertThat(m.find()).as("Statuszeile").isTrue();
        return m.group(1).replaceAll("<[^>]+>", "").replaceAll("\\s+", " ").strip();
    }
}
