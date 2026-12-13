package ch.janaclaudio.hochzeit.common;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

/**
 * HTTPS direkt in Spring Boot, geschaltet ueber {@code app.tls.aktiv} ({@code APP_TLS_AKTIV}).
 * Aus: reines HTTP, kein SSL-Bundle (sonst scheitert der Start ohne Dateien). An: SSL-Bundle
 * {@value #BUNDLE} aus {@code fullchain.pem} und {@code privkey.pem} in {@code app.tls.ordner}
 * ({@code APP_TLS_ORDNER}, Vorgabe {@code /data/tls}) mit {@code reload-on-update}; fehlt eine
 * Datei oder ist sie nicht lesbar, bricht der Start mit klarer Meldung ab. Woher die Dateien
 * kommen (von Hand, spaeter ACME), ist hier egal.
 *
 * <p>Laeuft nach dem Einlesen der Konfiguration (Profile, Env, Secrets), darum als
 * {@link EnvironmentPostProcessor} statt als YAML: Bundles aus {@code spring.ssl.bundle.*} laedt
 * Spring Boot immer.
 */
public class TlsKonfiguration implements EnvironmentPostProcessor, Ordered {

    static final String AKTIV = "app.tls.aktiv";
    static final String ORDNER = "app.tls.ordner";
    static final String ORDNER_VORGABE = "/data/tls";
    static final String BUNDLE = "wedding";
    static final String ZERTIFIKAT = "fullchain.pem";
    static final String SCHLUESSEL = "privkey.pem";
    static final String QUELLE = "hochzeitTls";

    @Override
    public int getOrder() {
        return Ordered.LOWEST_PRECEDENCE;
    }

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment umgebung, SpringApplication anwendung) {
        if (!umgebung.getProperty(AKTIV, Boolean.class, false)) {
            return;
        }
        Path ordner = Path.of(umgebung.getProperty(ORDNER, ORDNER_VORGABE));
        Path zertifikat = lesbar(ordner.resolve(ZERTIFIKAT));
        Path schluessel = lesbar(ordner.resolve(SCHLUESSEL));

        String praefix = "spring.ssl.bundle.pem." + BUNDLE + ".";
        Map<String, Object> werte = new LinkedHashMap<>();
        werte.put(praefix + "keystore.certificate", zertifikat.toString());
        werte.put(praefix + "keystore.private-key", schluessel.toString());
        werte.put(praefix + "reload-on-update", true);
        werte.put("server.ssl.bundle", BUNDLE);
        werte.put("server.ssl.enabled", true);
        umgebung.getPropertySources().addFirst(new MapPropertySource(QUELLE, werte));
    }

    private static Path lesbar(Path datei) {
        if (!Files.isRegularFile(datei) || !Files.isReadable(datei)) {
            throw new IllegalStateException("APP_TLS_AKTIV ist an, aber " + datei.toAbsolutePath()
                    + " fehlt oder ist nicht lesbar (APP_TLS_ORDNER pruefen)");
        }
        return datei.toAbsolutePath();
    }
}
