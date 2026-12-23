package ch.janaclaudio.hochzeit.gaeste;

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
import java.net.http.HttpResponse;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithMockUser;

/** „Einladungen senden“ bei aktivem Vorschau-Gate (Story 3.6): Warnung, Start trotzdem moeglich. */
@SpringBootTest(
        webEnvironment = WebEnvironment.RANDOM_PORT,
        properties = {
                Testdaten.ADMIN_EMAIL_PROPERTY,
                Testdaten.ADMIN_PASSWORT_PROPERTY,
                "vorschau.aktiv=true",
                "vorschau.passwort=Vorschau-Passwort-1",
                "vorschau.hmac-schluessel=hmac-schluessel-fuer-tests-mindestens-32-bytes",
                "app.versand.intervall=PT1H"})
@Import(MariaDbKontext.class)
@WithMockUser(roles = "ADMINISTRATOR")
class EinladungenGateIT {

    private static final String WARNUNG =
            "Das Vorschau-Passwort ist noch aktiv: Gäste kommen mit ihrem Link noch nicht hinein.";

    @Value("${local.server.port}")
    private int port;

    @Autowired
    private GaesteVerwaltung gaeste;

    @Test
    void warnungInVorschauUndBestaetigungStartBleibtMoeglich() throws Exception {
        gaeste.erfassen(new GastDaten("Muster", "Anna", "anna@x.ch", Set.of(Rolle.HOCHZEIT), Sprache.DE));
        Browser admin = Browser.http(port, "");
        admin.post("/vorschau", Map.of("passwort", "Vorschau-Passwort-1", "_csrf", csrf(admin.get("/vorschau"))));
        admin.post("/login", Map.of("email", Testdaten.ADMIN_EMAIL, "passwort", Testdaten.ADMIN_PASSWORT,
                "_csrf", csrf(admin.get("/login"))));

        String vorschau = admin.get("/admin/gaeste/einladungen").body();
        assertThat(vorschau).contains(WARNUNG);
        Matcher link = Pattern.compile("/senden\\?stand=([0-9a-f]{64})").matcher(vorschau);
        assertThat(link.find()).isTrue();

        HttpResponse<String> bestaetigung = admin.get("/admin/gaeste/einladungen/senden?stand=" + link.group(1));
        assertThat(bestaetigung.body()).contains(WARNUNG);
        assertThat(ort(admin.post("/admin/gaeste/einladungen/senden",
                Map.of("_csrf", csrf(bestaetigung), "stand", link.group(1))))).isEqualTo("/admin/versand");
    }
}
