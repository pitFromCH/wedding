package ch.janaclaudio.hochzeit.common;

import static org.assertj.core.api.Assertions.assertThat;

import ch.janaclaudio.hochzeit.common.SicherheitsKonfiguration.AbgelaufenesFormular;
import ch.janaclaudio.hochzeit.common.SicherheitsKonfiguration.ZielNachRolle;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.csrf.DefaultCsrfToken;
import org.springframework.security.web.csrf.InvalidCsrfTokenException;
import org.springframework.security.web.csrf.MissingCsrfTokenException;
import org.springframework.security.web.savedrequest.HttpSessionRequestCache;

/** Referer-Pruefung und Ziel nach dem Login bei abgelaufener Session (Retro Epic 2, Item 1). */
class AbgelaufenesFormularTest {

    private static MockHttpServletRequest mitReferer(String referer) {
        MockHttpServletRequest anfrage = new MockHttpServletRequest("POST", "/produktion/admin/gaeste/1/sperren");
        anfrage.setContextPath("/produktion");
        anfrage.setServerName("hochzeit.example.ch");
        if (referer != null) {
            anfrage.addHeader("Referer", referer);
        }
        return anfrage;
    }

    @ParameterizedTest
    @CsvSource({
            "https://hochzeit.example.ch/produktion/admin, /admin",
            "https://hochzeit.example.ch/produktion/admin/gaeste/1/sperren, /admin/gaeste/1/sperren",
            "http://HOCHZEIT.example.ch:8086/produktion/admin/gaeste?filter=gesperrt#x, /admin/gaeste",
            "https://hochzeit.example.ch/produktion/gast, /gast",
            "https://hochzeit.example.ch/produktion/gast/antwort, /gast/antwort"})
    void gueltigerRefererWirdZumPfadOhneKontextUndQuery(String referer, String erwartet) {
        assertThat(AbgelaufenesFormular.gepruefterReferer(mitReferer(referer))).isEqualTo(erwartet);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "https://boese.example/produktion/admin",
            "https://hochzeit.example.ch.boese.example/produktion/admin",
            "https://user@hochzeit.example.ch/produktion/admin",
            "ftp://hochzeit.example.ch/produktion/admin",
            "javascript:alert(1)",
            "/produktion/admin",
            "//boese.example/produktion/admin",
            "https://hochzeit.example.ch/admin/gaeste",
            "https://hochzeit.example.ch/produktionx/admin",
            "https://hochzeit.example.ch/produktion/administrator",
            "https://hochzeit.example.ch/produktion/datenschutz",
            "https://hochzeit.example.ch/produktion/api/x",
            "https://hochzeit.example.ch/produktion/admin/../login",
            "https://hochzeit.example.ch/produktion/admin/./gaeste",
            "https://hochzeit.example.ch/produktion/admin/%2e%2e/login",
            "https://hochzeit.example.ch/produktion/admin//gaeste",
            "https://hochzeit.example.ch/produktion/admin/",
            "https://hochzeit.example.ch/produktion/admin;x=1",
            "kein uri"})
    void ungueltigerRefererWirdVerworfen(String referer) {
        assertThat(AbgelaufenesFormular.gepruefterReferer(mitReferer(referer))).isNull();
    }

    @Test
    void ohneRefererKeinZiel() {
        assertThat(AbgelaufenesFormular.gepruefterReferer(mitReferer(null))).isNull();
    }

    /** Formulare der Gaeste stehen auf der Startseite und senden unter {@code /gast} (Story 5.2). */
    @ParameterizedTest
    @CsvSource(nullValues = "null", value = {
            "https://hochzeit.example.ch/produktion/, /gast/rueckmeldung, /gast/rueckmeldung",
            "https://hochzeit.example.ch/produktion/?lang=fr, /gast/rueckmeldung, /gast/rueckmeldung",
            "https://boese.example/produktion/, /gast/rueckmeldung, null",
            "https://hochzeit.example.ch/produktion/datenschutz, /gast/rueckmeldung, null",
            "null, /gast/rueckmeldung, null",
            "https://hochzeit.example.ch/produktion/, /admin/gaeste/neu, null",
            "https://hochzeit.example.ch/produktion/, /gast/%2e%2e/admin, null"})
    void vonDerStartseiteZaehltDieGastAdresseSelbst(String referer, String pfad, String erwartet) {
        MockHttpServletRequest anfrage = mitReferer(referer);
        anfrage.setRequestURI("/produktion" + pfad);
        assertThat(AbgelaufenesFormular.gastFormularDerStartseite(anfrage)).isEqualTo(erwartet);
    }

    @Test
    void ohneKontextpfad() {
        MockHttpServletRequest anfrage = mitReferer("https://hochzeit.example.ch/admin/gaeste/neu");
        anfrage.setContextPath("");

        assertThat(AbgelaufenesFormular.gepruefterReferer(anfrage)).isEqualTo("/admin/gaeste/neu");
    }

    @Test
    void ungueltigerRefererEntferntAltesZiel() throws Exception {
        MockHttpServletRequest anfrage = mitReferer("https://boese.example/produktion/admin");
        anfrage.setRequestURI("/produktion/admin/gaeste/neu");
        anfrage.addParameter("_csrf", "alt");
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(SicherheitsKonfiguration.ZIEL_NACH_LOGIN, "/admin/gaeste");
        anfrage.setSession(session);
        MockHttpServletResponse antwort = new MockHttpServletResponse();

        new AbgelaufenesFormular().handle(anfrage, antwort, new MissingCsrfTokenException("alt"));

        assertThat(antwort.getRedirectedUrl()).isEqualTo("/produktion/login?abgelaufen");
        assertThat(session.getAttribute(SicherheitsKonfiguration.ZIEL_NACH_LOGIN)).isNull();
    }

    // ------------------------------------------------------------ Link-Seite (Story 3.2)

    private static MockHttpServletResponse linkPost(String uri, String csrf, AccessDeniedException ausnahme)
            throws Exception {
        MockHttpServletRequest anfrage = new MockHttpServletRequest("POST", "/produktion" + uri);
        anfrage.setContextPath("/produktion");
        if (csrf != null) {
            anfrage.addParameter("_csrf", csrf);
        }
        MockHttpServletResponse antwort = new MockHttpServletResponse();
        new AbgelaufenesFormular().handle(anfrage, antwort, ausnahme);
        return antwort;
    }

    @Test
    void linkPostMitCsrfFehlerFuehrtZurueckAufDenLink() throws Exception {
        String uri = "/link/Abc-123_xyz";
        assertThat(linkPost(uri, "alt", new MissingCsrfTokenException("alt")).getRedirectedUrl())
                .isEqualTo("/produktion" + uri);
        assertThat(linkPost(uri, null, new MissingCsrfTokenException(null)).getRedirectedUrl())
                .isEqualTo("/produktion" + uri);
        assertThat(linkPost(uri, null, new InvalidCsrfTokenException(new DefaultCsrfToken("X", "_csrf", "a"), null))
                .getRedirectedUrl()).isEqualTo("/produktion" + uri);
    }

    @Test
    void andereFehlerAufDemLinkBleiben403() throws Exception {
        MockHttpServletResponse anderer = linkPost("/link/abc", "x", new AccessDeniedException("nein"));
        assertThat(anderer.getRedirectedUrl()).isNull();
        assertThat(anderer.getStatus()).isEqualTo(403);
        for (String uri : new String[] {"/link/abc/mehr", "/link/", "/link/a%2Fb", "/linkx/abc"}) {
            MockHttpServletResponse antwort = linkPost(uri, null, new MissingCsrfTokenException(null));
            assertThat(antwort.getRedirectedUrl()).as(uri).isNull();
            assertThat(antwort.getStatus()).as(uri).isEqualTo(403);
        }
    }

    @Test
    void passwortVergessenFuehrtNurBeiAbgelaufenerSessionZurueckZumFormular() throws Exception {
        String uri = "/passwort-vergessen";
        assertThat(linkPost(uri, "alt", new MissingCsrfTokenException("alt")).getRedirectedUrl())
                .isEqualTo("/produktion" + uri);
        assertThat(linkPost(uri, null, new MissingCsrfTokenException(null)).getStatus()).isEqualTo(403);
    }

    // ------------------------------------------------------------ ZielNachRolle

    private static String zielNachLogin(String gemerkt, String rolle, boolean gespeicherteAnfrage) throws Exception {
        MockHttpServletRequest anfrage = new MockHttpServletRequest("POST", "/login");
        MockHttpSession session = new MockHttpSession();
        anfrage.setSession(session);
        MockHttpServletResponse antwort = new MockHttpServletResponse();
        if (gespeicherteAnfrage) {
            MockHttpServletRequest vorher = new MockHttpServletRequest("GET", "/admin/fotos");
            vorher.setSession(session);
            new HttpSessionRequestCache().saveRequest(vorher, antwort);
        }
        if (gemerkt != null) {
            session.setAttribute(SicherheitsKonfiguration.ZIEL_NACH_LOGIN, gemerkt);
        }

        new ZielNachRolle(new SprachKonfiguration("").localeResolver()).onAuthenticationSuccess(anfrage, antwort,
                new TestingAuthenticationToken("x", "y", "ROLE_" + rolle));

        assertThat(session.getAttribute(SicherheitsKonfiguration.ZIEL_NACH_LOGIN)).as("aufgeraeumt").isNull();
        return antwort.getRedirectedUrl();
    }

    @Test
    void zielNachDemLogin() throws Exception {
        assertThat(zielNachLogin("/admin/gaeste/1/sperren", "ADMINISTRATOR", false))
                .isEqualTo("/admin/gaeste/1/sperren");
        assertThat(zielNachLogin(null, "ADMINISTRATOR", false)).isEqualTo("/admin");
        assertThat(zielNachLogin("/gast/antwort", "HOCHZEIT", false)).isEqualTo("/gast/antwort");
        assertThat(zielNachLogin("/admin/gaeste", "HOCHZEIT", false)).isEqualTo("/");
        assertThat(zielNachLogin("/admin", "HOCHZEIT", false)).isEqualTo("/");
        assertThat(zielNachLogin(null, "HOCHZEIT", false)).isEqualTo("/");
        assertThat(zielNachLogin(null, "", false)).as("Gast ohne Rolle").isEqualTo("/");
        assertThat(zielNachLogin("/admin/gaeste", "ADMINISTRATOR", true)).as("gespeicherte Anfrage hat Vorrang")
                .contains("/admin/fotos");
    }
}
