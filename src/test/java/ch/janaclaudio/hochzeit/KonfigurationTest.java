package ch.janaclaudio.hochzeit;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.env.PropertySource;
import org.springframework.core.io.ClassPathResource;

/**
 * Prueft Werte aus application.yaml, die die ITs ueberschreiben (Story 1.2).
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
    }

    @Test
    void sessionCookieNurAufDerNasSecure() {
        assertThat(lade("application-nas.yaml").getProperty("server.servlet.session.cookie.secure")).isEqualTo(true);
        assertThat(basis.getProperty("server.servlet.session.cookie.secure")).isNull();
        assertThat(String.valueOf(basis.getProperty("server.servlet.session.cookie.http-only"))).isEqualTo("true");
        assertThat(String.valueOf(basis.getProperty("server.servlet.session.cookie.same-site"))).isEqualTo("lax");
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
