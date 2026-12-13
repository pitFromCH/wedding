package ch.janaclaudio.hochzeit.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.WebApplicationType;
import org.springframework.context.annotation.Configuration;
import org.springframework.mock.env.MockEnvironment;

/**
 * TLS-Schalter (Story 1.5): aus = kein SSL-Bundle, an = Bundle aus den PEM-Dateien mit
 * Neuladen, an ohne Dateien = Startabbruch mit klarer Meldung.
 */
class TlsKonfigurationTest {

    static final Path TEST_PEM = Path.of("src/test/resources/tls");

    private final TlsKonfiguration tls = new TlsKonfiguration();

    @Test
    void ausSetztNichts() {
        MockEnvironment umgebung = new MockEnvironment();
        tls.postProcessEnvironment(umgebung, null);

        assertThat(umgebung.getPropertySources().contains(TlsKonfiguration.QUELLE)).isFalse();
        assertThat(umgebung.getProperty("server.ssl.bundle")).isNull();
    }

    @Test
    void anMitDateienSetztBundleMitNeuladen() {
        MockEnvironment umgebung = new MockEnvironment()
                .withProperty(TlsKonfiguration.AKTIV, "true")
                .withProperty(TlsKonfiguration.ORDNER, TEST_PEM.toString());
        tls.postProcessEnvironment(umgebung, null);

        assertThat(umgebung.getProperty("server.ssl.bundle")).isEqualTo("wedding");
        assertThat(umgebung.getProperty("server.ssl.enabled")).isEqualTo("true");
        assertThat(umgebung.getProperty("spring.ssl.bundle.pem.wedding.reload-on-update")).isEqualTo("true");
        assertThat(umgebung.getProperty("spring.ssl.bundle.pem.wedding.keystore.certificate"))
                .endsWith("fullchain.pem");
        assertThat(umgebung.getProperty("spring.ssl.bundle.pem.wedding.keystore.private-key"))
                .endsWith("privkey.pem");
    }

    @Test
    void anOhneDateienBrichtAb(@TempDir Path leer) throws Exception {
        MockEnvironment ohne = new MockEnvironment()
                .withProperty(TlsKonfiguration.AKTIV, "true")
                .withProperty(TlsKonfiguration.ORDNER, leer.toString());
        assertThatThrownBy(() -> tls.postProcessEnvironment(ohne, null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("fullchain.pem")
                .hasMessageContaining("APP_TLS_AKTIV");

        Files.copy(TEST_PEM.resolve("fullchain.pem"), leer.resolve("fullchain.pem"));
        assertThatThrownBy(() -> tls.postProcessEnvironment(ohne, null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("privkey.pem");
    }

    @Test
    void startBrichtAbOhneDateien(@TempDir Path leer) {
        SpringApplication anwendung = new SpringApplication(Leer.class);
        anwendung.setWebApplicationType(WebApplicationType.NONE);

        assertThatThrownBy(() -> anwendung.run("--app.tls.aktiv=true", "--app.tls.ordner=" + leer))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("fullchain.pem");
    }

    @Configuration(proxyBeanMethods = false)
    static class Leer {
    }
}
