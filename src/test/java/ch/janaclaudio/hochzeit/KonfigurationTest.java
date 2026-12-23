package ch.janaclaudio.hochzeit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.IOException;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.core.env.PropertySource;
import org.springframework.core.io.ClassPathResource;

/**
 * Prueft Werte aus application.yaml, die die ITs ueberschreiben (Story 1.2), und die Vorgaben
 * des Profils {@code nas} (Story 1.5).
 */
class KonfigurationTest {

    private final PropertySource<?> basis = lade("application.yaml");

    @Test
    void secretsWerdenAlsConfigtreeEingelesen() {
        assertThat(String.valueOf(basis.getProperty("spring.config.import")))
                .isEqualTo("optional:configtree:/run/secrets/");
    }

    @Test
    void managementLaeuftIntern() {
        // Der HEALTHCHECK im Dockerfile ruft http://127.0.0.1:8081/actuator/health auf.
        assertThat(basis.getProperty("management.server.port")).isEqualTo(8081);
        assertThat(String.valueOf(basis.getProperty("management.server.address"))).isEqualTo("127.0.0.1");
        // Auch bei HTTPS auf dem App-Port bleibt der Healthcheck reines HTTP.
        assertThat(basis.getProperty("management.server.ssl.enabled")).isEqualTo(false);
    }

    @Test
    void sessionCookieNurAufDerNasSecure() {
        assertThat(lade("application-nas.yaml").getProperty("server.servlet.session.cookie.secure")).isEqualTo(true);
        assertThat(basis.getProperty("server.servlet.session.cookie.secure")).isNull();
        assertThat(String.valueOf(basis.getProperty("server.servlet.session.cookie.http-only"))).isEqualTo("true");
        assertThat(String.valueOf(basis.getProperty("server.servlet.session.cookie.same-site"))).isEqualTo("lax");
    }

    @Test
    void basisOhneGateOhneTlsMitFrameworkForwarding() {
        assertThat(String.valueOf(basis.getProperty("vorschau.aktiv"))).isEqualTo("${VORSCHAU_AKTIV:false}");
        assertThat(String.valueOf(basis.getProperty("app.tls.aktiv"))).isEqualTo("${APP_TLS_AKTIV:false}");
        assertThat(String.valueOf(basis.getProperty("server.forward-headers-strategy"))).isEqualTo("framework");
    }

    /** Jede Variable fuer Massenlaeufe erreicht ihre eigene Einstellung (Story 3.6). */
    @Test
    void massenversandVariablen() {
        assertThat(String.valueOf(basis.getProperty("app.versand.etappe"))).isEqualTo("${APP_VERSAND_ETAPPE:50}");
        assertThat(String.valueOf(basis.getProperty("app.versand.pause"))).isEqualTo("${APP_VERSAND_PAUSE:PT1M}");
        assertThat(String.valueOf(basis.getProperty("app.versand.tageskontingent")))
                .isEqualTo("${APP_VERSAND_TAGESKONTINGENT:500}");
    }

    /**
     * Profil {@code nas} ohne {@code APP_CONTEXT_PATH}, {@code VORSCHAU_AKTIV}, {@code APP_TLS_AKTIV}:
     * Kontextpfad {@code /produktion}, Gate und TLS an, keinen Forwarded-Headern vertrauen.
     * Gestartet wird nur die Konfiguration (ohne Web und Datenbank), mit den Test-PEM-Dateien.
     */
    @Test
    void profilNasVorgaben() {
        for (String variable : List.of("APP_CONTEXT_PATH", "VORSCHAU_AKTIV", "APP_TLS_AKTIV")) {
            assumeTrue(System.getenv(variable) == null, variable + " ist in Env gesetzt");
        }
        SpringApplication anwendung = new SpringApplication(Leer.class);
        anwendung.setWebApplicationType(WebApplicationType.NONE);
        anwendung.setAdditionalProfiles("nas");
        try (ConfigurableApplicationContext kontext = anwendung.run("--app.tls.ordner=src/test/resources/tls")) {
            Environment umgebung = kontext.getEnvironment();
            assertThat(umgebung.getProperty("server.servlet.context-path")).isEqualTo("/produktion");
            assertThat(umgebung.getProperty("vorschau.aktiv", Boolean.class)).isTrue();
            assertThat(umgebung.getProperty("app.tls.aktiv", Boolean.class)).isTrue();
            assertThat(umgebung.getProperty("server.ssl.bundle")).isEqualTo("wedding");
            assertThat(umgebung.getProperty("server.forward-headers-strategy")).isEqualTo("none");
            assertThat(umgebung.getProperty("server.servlet.session.cookie.secure", Boolean.class)).isTrue();
        }
    }

    @Configuration(proxyBeanMethods = false)
    static class Leer {
    }

    private static PropertySource<?> lade(String datei) {
        try {
            List<PropertySource<?>> quellen =
                    new YamlPropertySourceLoader().load(datei, new ClassPathResource(datei));
            assertThat(quellen).hasSize(1);
            return quellen.getFirst();
        } catch (IOException e) {
            throw new IllegalStateException(datei + " nicht lesbar", e);
        }
    }
}
