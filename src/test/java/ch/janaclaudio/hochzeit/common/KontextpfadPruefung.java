package ch.janaclaudio.hochzeit.common;

import static ch.janaclaudio.hochzeit.common.Browser.csrf;
import static ch.janaclaudio.hochzeit.common.Browser.ort;
import static ch.janaclaudio.hochzeit.common.Browser.setCookie;
import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;

/**
 * Gemeinsame Pruefungen fuer den Betrieb unter einem Kontextpfad (Story 1.5): Login, Logout,
 * Redirects und Cookie-Pfade relativ zum Kontext; hinter einem Proxy mit
 * {@code X-Forwarded-Proto: https} nur {@code https}-Locations. Die Unterklassen starten die
 * App mit {@code /produktion} (Gate an) und {@code /} (Gate aus, wie nach dem Go-live).
 */
abstract class KontextpfadPruefung {

    @Value("${local.server.port}")
    private int port;

    @Autowired
    private VorschauSperre sperre;

    /** Kontextpfad wie in URLs ({@code /produktion} oder leer fuer {@code /}). */
    abstract String kontext();

    abstract boolean gateAktiv();

    /** Pfad, den Cookies tragen. */
    private String cookiePfad() {
        return kontext().isEmpty() ? "/" : kontext();
    }

    @BeforeEach
    void sperreLeeren() {
        sperre.zuruecksetzen();
    }

    Browser browser() {
        return Browser.http(port, kontext());
    }

    /** Neuer Browser, bei aktivem Gate schon mit Vorschau-Cookie. */
    Browser entsperrterBrowser(String... header) throws IOException, InterruptedException {
        Browser browser = browser();
        if (gateAktiv()) {
            HttpResponse<String> seite = browser.get("/vorschau", header);
            assertThat(seite.statusCode()).isEqualTo(200);
            HttpResponse<String> antwort = browser.post("/vorschau",
                    Map.of("passwort", GateTestKontext.PASSWORT, "_csrf", csrf(seite)), header);
            assertThat(antwort.statusCode()).isIn(302, 303);
            assertThat(browser.cookie(VorschauCookie.NAME)).isPresent();
        }
        return browser;
    }

    @Test
    void loginUndLogoutUnterDemKontextpfad() throws Exception {
        HttpResponse<String> anonym = entsperrterBrowser().get("/admin");
        assertThat(anonym.statusCode()).isEqualTo(302);
        assertThat(ort(anonym)).isEqualTo(kontext() + "/login");

        Browser browser = entsperrterBrowser();

        HttpResponse<String> seite = browser.get("/login");
        assertThat(seite.statusCode()).isEqualTo(200);
        assertThat(seite.body()).contains("action=\"" + kontext() + "/login\"");

        HttpResponse<String> login = browser.post("/login", Map.of("email", GateTestKontext.ADMIN_EMAIL,
                "passwort", GateTestKontext.ADMIN_PASSWORT, "_csrf", csrf(seite)));
        assertThat(login.statusCode()).isEqualTo(302);
        assertThat(ort(login)).isEqualTo(kontext() + "/admin");
        assertThat(setCookie(login, "JSESSIONID")).contains("Path=" + cookiePfad() + ";");

        HttpResponse<String> admin = browser.get("/admin");
        assertThat(admin.statusCode()).isEqualTo(200);
        assertThat(admin.body())
                .contains("href=\"" + kontext() + "/admin/gaeste\"")
                .contains("action=\"" + kontext() + "/logout\"");

        HttpResponse<String> logout = browser.post("/logout", Map.of("_csrf", csrf(admin)));
        assertThat(logout.statusCode()).isEqualTo(302);
        assertThat(ort(logout)).isEqualTo(kontext() + "/login?abgemeldet");
        assertThat(browser.get("/admin").statusCode()).isEqualTo(302);
    }

    @Test
    void sprachCookieGiltFuerDenKontextpfad() throws Exception {
        HttpResponse<String> antwort = entsperrterBrowser().get("/?lang=fr");

        assertThat(antwort.statusCode()).isEqualTo(200);
        assertThat(setCookie(antwort, "sprache")).contains("Path=" + cookiePfad() + ";");
        assertThat(antwort.body()).contains("href=\"" + kontext() + "/datenschutz\"");
    }

    @Test
    void vorschauJeNachGate() throws Exception {
        Browser browser = browser();
        if (!gateAktiv()) {
            assertThat(browser.get("/vorschau").statusCode()).isEqualTo(404);
            assertThat(browser.get("/datenschutz").statusCode()).isEqualTo(200);
            return;
        }
        HttpResponse<String> gate = browser.get("/datenschutz");
        assertThat(gate.statusCode()).isEqualTo(302);
        assertThat(ort(gate)).isEqualTo(kontext() + "/vorschau?ziel=%2Fdatenschutz");

        HttpResponse<String> seite = browser.get("/vorschau?ziel=%2Fdatenschutz");
        HttpResponse<String> antwort = browser.post("/vorschau", Map.of("passwort", GateTestKontext.PASSWORT,
                "ziel", "/datenschutz", "_csrf", csrf(seite)));
        assertThat(ort(antwort)).isEqualTo(kontext() + "/datenschutz");
        assertThat(setCookie(antwort, VorschauCookie.NAME)).contains("Path=" + cookiePfad() + ";");
    }

    @Test
    void hinterProxyNurHttpsLocations() throws Exception {
        String[] proxy = {"X-Forwarded-Proto", "https"};
        List<HttpResponse<String>> redirects = new ArrayList<>();

        if (gateAktiv()) {
            redirects.add(browser().get("/admin", proxy));
        }
        Browser browser = entsperrterBrowser(proxy);
        redirects.add(browser.get("/admin", proxy));
        HttpResponse<String> seite = browser.get("/login", proxy);
        HttpResponse<String> login = browser.post("/login", Map.of("email", GateTestKontext.ADMIN_EMAIL,
                "passwort", GateTestKontext.ADMIN_PASSWORT, "_csrf", csrf(seite)), proxy);
        redirects.add(login);
        HttpResponse<String> admin = browser.get("/admin", proxy);
        assertThat(admin.statusCode()).isEqualTo(200);
        redirects.add(browser.post("/logout", Map.of("_csrf", csrf(admin)), proxy));

        // Absolute Locations (ForwardedHeaderFilter, Status 302 oder 303) nur mit https; relative
        // Locations loest der Browser gegen die https-Adresse auf, sie duerfen nur nicht host-relativ sein.
        for (HttpResponse<String> antwort : redirects) {
            assertThat(antwort.statusCode()).as(antwort.uri().toString()).isIn(302, 303);
            assertThat(ort(antwort)).as(antwort.uri().toString())
                    .matches("(https://[^/]+)?" + kontext() + "/(?!/).*")
                    .doesNotStartWith("http:");
        }
        assertThat(redirects).as("mindestens ein absoluter Redirect")
                .anyMatch(antwort -> ort(antwort).startsWith("https://"));
    }
}
