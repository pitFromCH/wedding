package ch.janaclaudio.hochzeit.testbasis;

import org.springframework.jdbc.core.JdbcTemplate;

/** Gemeinsame Konstanten und Aufraeumen fuer ITs auf der Test-Basis. */
public final class Testdaten {

    public static final String ADMIN_EMAIL = "admin@example.ch";
    public static final String ADMIN_PASSWORT = "Admin-Passwort-1";
    public static final String ADMIN_EMAIL_PROPERTY = "zugang.admin.email=" + ADMIN_EMAIL;
    public static final String ADMIN_PASSWORT_PROPERTY = "zugang.admin.passwort=" + ADMIN_PASSWORT;

    private Testdaten() {
    }

    /** Setzt den Anmeldeschluss auf den Stand der Migration zurueck (nicht gesetzt). */
    public static void ohneAnmeldeschluss(JdbcTemplate jdbc) {
        jdbc.update("UPDATE anmeldeschluss SET ende = NULL, version = 0");
    }

    /**
     * Loescht Rueckmeldungen (auch die des Admin-Kontos), Outbox, Massenlaeufe, Magic Links, alle Haushalte
     * und alle Konten ausser dem Admin-Konto aus der Konfiguration (Reihenfolge der Fremdschluessel).
     */
    public static void leereGaeste(JdbcTemplate jdbc) {
        jdbc.update("DELETE FROM rueckmeldung_antwort");
        jdbc.update("DELETE FROM rueckmeldung");
        jdbc.update("DELETE FROM mail_auftrag");
        jdbc.update("DELETE FROM mail_lauf");
        jdbc.update("DELETE FROM magic_link");
        jdbc.update("DELETE FROM haushalt");
        jdbc.update("DELETE FROM konto_rolle WHERE konto_id IN (SELECT id FROM konto WHERE email <> ?)", ADMIN_EMAIL);
        jdbc.update("DELETE FROM konto WHERE email <> ?", ADMIN_EMAIL);
    }
}
