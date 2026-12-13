package ch.janaclaudio.hochzeit.common;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.mariadb.MariaDBContainer;

/**
 * Gemeinsame Einstellungen der ITs mit aktivem Vorschau-Gate. Klassen mit denselben
 * {@code @SpringBootTest}-Properties und {@code @Import(GateTestKontext.Datenbank.class)} teilen
 * sich einen Spring-Kontext (und eine MariaDB); die Sperre wird darum vor jedem Test geleert.
 */
final class GateTestKontext {

    static final String PASSWORT = "Vorschau-Passwort-1";
    static final String SCHLUESSEL = "hmac-schluessel-fuer-tests-mindestens-32-bytes";
    static final String ADMIN_EMAIL = "admin@example.ch";
    static final String ADMIN_PASSWORT = "Admin-Passwort-1";

    static final String AKTIV = "vorschau.aktiv=true";
    static final String PASSWORT_PROPERTY = "vorschau.passwort=" + PASSWORT;
    static final String SCHLUESSEL_PROPERTY = "vorschau.hmac-schluessel=" + SCHLUESSEL;
    static final String ADMIN_EMAIL_PROPERTY = "zugang.admin.email=" + ADMIN_EMAIL;
    static final String ADMIN_PASSWORT_PROPERTY = "zugang.admin.passwort=" + ADMIN_PASSWORT;
    static final String MANAGEMENT_PORT = "management.server.port=0";

    private GateTestKontext() {
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class Datenbank {

        @Bean
        @ServiceConnection
        MariaDBContainer datenbank() {
            return new MariaDBContainer("mariadb:10.11");
        }
    }
}
