package ch.janaclaudio.hochzeit.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.web.servlet.FilterRegistrationBean;

/**
 * Start des Vorschau-Gates (Story 1.5): aktiv nur mit Passwort und Schluessel >= 32 Bytes,
 * Meldungen ohne Werte; aus = kein Gate-Filter. Dazu die reinen Pfadregeln (Ausnahmen, Ziel).
 */
class VorschauKonfigurationTest {

    private static final String SCHLUESSEL = "ein-hmac-schluessel-mit-genug-bytes-1234";
    private static final String PASSWORT = "Geheimes-Vorschau-Passwort";

    private final ApplicationContextRunner kontext = new ApplicationContextRunner()
            .withUserConfiguration(VorschauKonfiguration.class)
            .withBean(Clock.class, Clock::systemUTC);

    @Test
    void ausOhneGateFilter() {
        kontext.withPropertyValues("vorschau.aktiv=false").run(k -> {
            assertThat(k).hasNotFailed();
            assertThat(k).doesNotHaveBean(VorschauCookie.class);
            assertThat(k).hasSingleBean(VorschauSperre.class);
            assertThat(k.getBeansOfType(FilterRegistrationBean.class)).containsOnlyKeys("sicherheitsHeaderFilter");
        });
    }

    @Test
    void anMitPasswortUndSchluessel() {
        kontext.withPropertyValues("vorschau.aktiv=true", "vorschau.passwort=" + PASSWORT,
                "vorschau.hmac-schluessel=" + SCHLUESSEL).run(k -> {
            assertThat(k).hasNotFailed();
            assertThat(k).hasSingleBean(VorschauCookie.class);
            assertThat(k.getBeansOfType(FilterRegistrationBean.class))
                    .containsOnlyKeys("sicherheitsHeaderFilter", "vorschauFilter");
            assertThat(k.getBean(VorschauEigenschaften.class).toString())
                    .doesNotContain(PASSWORT, SCHLUESSEL);
        });
    }

    @Test
    void anOhnePasswortBrichtAb() {
        kontext.withPropertyValues("vorschau.aktiv=true", "vorschau.passwort=",
                "vorschau.hmac-schluessel=" + SCHLUESSEL).run(k -> {
            assertThat(k).hasFailed();
            assertThat(k.getStartupFailure()).rootCause()
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("VORSCHAU_PASSWORT");
            assertThat(alleMeldungen(k.getStartupFailure())).doesNotContain(SCHLUESSEL);
        });
    }

    @Test
    void anMitKurzemSchluesselBrichtAb() {
        String kurz = "nur-31-bytes-lang-0123456789abc";
        assertThat(kurz).hasSize(31);
        kontext.withPropertyValues("vorschau.aktiv=true", "vorschau.passwort=" + PASSWORT,
                "vorschau.hmac-schluessel=" + kurz).run(k -> {
            assertThat(k).hasFailed();
            assertThat(k.getStartupFailure()).rootCause()
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("VORSCHAU_HMAC_SCHLUESSEL");
            assertThat(alleMeldungen(k.getStartupFailure())).doesNotContain(kurz, PASSWORT);
        });
        kontext.withPropertyValues("vorschau.aktiv=true", "vorschau.passwort=" + PASSWORT).run(k ->
                assertThat(k.getStartupFailure()).rootCause().hasMessageContaining("VORSCHAU_HMAC_SCHLUESSEL"));
        // 40 Leerzeichen sind lang genug, aber kein Schluessel.
        assertThatThrownBy(() -> new VorschauEigenschaften(true, PASSWORT, " ".repeat(40)).pruefe())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("VORSCHAU_HMAC_SCHLUESSEL");
    }

    @Test
    void ausnahmenVomGate() {
        for (String pfad : new String[] {"/vorschau", "/error", "/css/guest-abc.css", "/js/countdown.js",
                "/img/favicon.svg", "/vendor/bootstrap/bootstrap.min.css"}) {
            assertThat(VorschauFilter.ausgenommen(pfad)).as(pfad).isTrue();
        }
        for (String pfad : new String[] {"/", "/admin", "/login", "/vorschau/x", "/vorschaux", "/errors",
                "/css", "/datenschutz"}) {
            assertThat(VorschauFilter.ausgenommen(pfad)).as(pfad).isFalse();
        }
    }

    @Test
    void zielNurKontextrelativ() {
        assertThat(VorschauController.sicheresZiel("/admin?x=1")).isEqualTo("/admin?x=1");
        assertThat(VorschauController.sicheresZiel("/")).isEqualTo("/");
        for (String fremd : new String[] {null, "", "//evil.ch", "https://evil.ch", "http://evil.ch/x",
                "evil.ch", "/\\evil.ch", "\\\\evil.ch", "javascript:alert(1)", "/a b", "/a\r\nSet-Cookie: x",
                "/ä", "/\tx"}) {
            assertThat(VorschauController.sicheresZiel(fremd)).as(String.valueOf(fremd)).isEqualTo("/");
        }
    }

    private static String alleMeldungen(Throwable fehler) {
        StringBuilder text = new StringBuilder();
        for (Throwable t = fehler; t != null; t = t.getCause()) {
            text.append(t.getMessage()).append('\n');
        }
        return text.toString();
    }
}
