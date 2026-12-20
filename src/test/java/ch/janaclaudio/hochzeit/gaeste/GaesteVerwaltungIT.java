package ch.janaclaudio.hochzeit.gaeste;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ch.janaclaudio.hochzeit.common.Rolle;
import ch.janaclaudio.hochzeit.common.Sprache;
import ch.janaclaudio.hochzeit.gaeste.service.EmailVergebenException;
import ch.janaclaudio.hochzeit.gaeste.service.GaesteFilter;
import ch.janaclaudio.hochzeit.gaeste.service.GaesteListe;
import ch.janaclaudio.hochzeit.gaeste.service.GaesteVerwaltung;
import ch.janaclaudio.hochzeit.gaeste.service.GastAnsicht;
import ch.janaclaudio.hochzeit.gaeste.service.GastDaten;
import ch.janaclaudio.hochzeit.gaeste.service.GastKonfliktException;
import ch.janaclaudio.hochzeit.gaeste.service.GastNichtGefundenException;
import ch.janaclaudio.hochzeit.gaeste.service.KontoWirdGeloescht;
import ch.janaclaudio.hochzeit.gaeste.service.Richtung;
import ch.janaclaudio.hochzeit.gaeste.service.Sortierung;
import ch.janaclaudio.hochzeit.testbasis.Testdaten;
import ch.janaclaudio.hochzeit.zugang.service.KontoDaten;
import ch.janaclaudio.hochzeit.zugang.service.KontoVerwaltung;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.ApplicationEvent;
import org.springframework.context.ApplicationListener;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.PayloadApplicationEvent;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.test.context.support.WithMockUser;

/**
 * Gaeste erfassen, aendern und auflisten (Story 2.1) sowie sperren, reaktivieren und loeschen
 * (Story 2.2) gegen eine echte Datenbank; laeuft ueber
 * {@link GaesteVerwaltungMariaDbIT} und {@link GaesteVerwaltungPostgresIT} auf beiden DBs.
 */
@WithMockUser(roles = "ADMINISTRATOR")
@ExtendWith(OutputCaptureExtension.class)
abstract class GaesteVerwaltungIT {

    @Autowired
    private GaesteVerwaltung gaeste;

    @Autowired
    private KontoVerwaltung konten;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private ConfigurableApplicationContext kontext;

    /** Empfaengt {@link KontoWirdGeloescht} wie ein spaeterer Bereich; wirft auf Wunsch. */
    private final Zuhoerer zuhoerer = new Zuhoerer();

    @BeforeEach
    void leer() {
        Testdaten.leereGaeste(jdbc);
        kontext.addApplicationListener(zuhoerer);
    }

    @AfterEach
    void zuhoererEntfernen() {
        kontext.removeApplicationListener(zuhoerer);
    }

    // ---------------------------------------------------------------- Erfassen

    @Test
    void erfassenLegtHaushaltUndKontoOhnePasswortAn(CapturedOutput ausgabe) {
        GastAnsicht gast = gaeste.erfassen(daten("Muster", "Anna", " Anna.Muster@Example.CH ",
                EnumSet.of(Rolle.APERO, Rolle.HOCHZEIT), Sprache.FR));

        assertThat(gast.name()).isEqualTo("Muster");
        assertThat(gast.email()).isEqualTo("anna.muster@example.ch");
        assertThat(gast.rollen()).containsExactly(Rolle.APERO, Rolle.HOCHZEIT);
        assertThat(gast.sprache()).isEqualTo(Sprache.FR);
        assertThat(gast.einladung()).isEqualTo("NICHT_EINGELADEN");

        Map<String, Object> haushalt = jdbc.queryForMap(
                "SELECT name, vorname, einladungsstatus, konto_id, version, erstellt_am FROM haushalt WHERE id = ?",
                gast.id());
        assertThat(haushalt.get("name")).isEqualTo("Muster");
        assertThat(haushalt.get("vorname")).isEqualTo("Anna");
        assertThat(haushalt.get("einladungsstatus")).isEqualTo("NICHT_EINGELADEN");
        assertThat(haushalt.get("erstellt_am")).isNotNull();
        Map<String, Object> konto = jdbc.queryForMap(
                "SELECT email, passwort_hash, sprache FROM konto WHERE id = ?", haushalt.get("konto_id"));
        assertThat(konto.get("email")).isEqualTo("anna.muster@example.ch");
        assertThat(konto.get("passwort_hash")).isNull();
        assertThat(konto.get("sprache")).isEqualTo("FR");
        assertThat(jdbc.queryForList("SELECT rolle FROM konto_rolle WHERE konto_id = ?", String.class,
                haushalt.get("konto_id"))).containsExactlyInAnyOrder("APERO", "HOCHZEIT");
        assertThat(ausgabe.getAll()).doesNotContainIgnoringCase("anna.muster@example.ch").doesNotContain("Muster");
    }

    @Test
    void doppelteEmailOhneGrossKleinschreibungWirdAbgelehnt() {
        gaeste.erfassen(daten("Muster", "Anna", "anna@x.ch", EnumSet.of(Rolle.APERO), Sprache.DE));

        assertThatThrownBy(() -> gaeste.erfassen(daten("Andere", "Anna", "Anna@X.ch", EnumSet.of(Rolle.APERO),
                Sprache.DE))).isInstanceOf(EmailVergebenException.class);
        assertThat(anzahl("haushalt")).isEqualTo(1);
        assertThat(anzahl("konto")).isEqualTo(2); // Admin + Anna
    }

    @Test
    void emailDesAdminkontosIstVergeben() {
        assertThatThrownBy(() -> gaeste.erfassen(daten("Admin", "Peter", "ADMIN@example.ch",
                EnumSet.of(Rolle.HOCHZEIT), Sprache.DE))).isInstanceOf(EmailVergebenException.class);
        assertThat(anzahl("haushalt")).isZero();
    }

    @Test
    void haushaltUndKontoInEinerTransaktion() {
        String zuLang = "x".repeat(101);

        assertThatThrownBy(() -> gaeste.erfassen(daten(zuLang, "Anna", "anna@x.ch", EnumSet.of(Rolle.APERO),
                Sprache.DE))).isNotNull();
        assertThat(anzahl("haushalt")).isZero();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM konto WHERE email = 'anna@x.ch'", Long.class))
                .isZero();
    }

    @Test
    @WithMockUser(roles = "HOCHZEIT")
    void ohneAdministratorKeinZugriff() {
        assertThatThrownBy(() -> gaeste.anzahl()).isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> konten.fuer(List.of(1L))).isInstanceOf(AccessDeniedException.class);
    }

    // ------------------------------------------------------------------ Aendern

    @Test
    void aendernSpeichertHaushaltUndKonto() {
        GastAnsicht gast = gaeste.erfassen(daten("Muster", "Anna", "anna@x.ch", EnumSet.of(Rolle.APERO),
                Sprache.DE));

        GastAnsicht neu = gaeste.aendern(gast.id(), gast.haushaltVersion(), gast.kontoVersion(),
                daten(" Muster-Meier ", "Anna", "ANNA.MEIER@x.ch", EnumSet.of(Rolle.HOCHZEIT, Rolle.ADMINISTRATOR),
                        Sprache.IT));

        assertThat(neu.name()).isEqualTo("Muster-Meier");
        assertThat(neu.email()).isEqualTo("anna.meier@x.ch");
        assertThat(neu.rollen()).containsExactly(Rolle.HOCHZEIT, Rolle.ADMINISTRATOR);
        assertThat(neu.sprache()).isEqualTo(Sprache.IT);
        assertThat(neu.haushaltVersion()).isGreaterThan(gast.haushaltVersion());
        assertThat(neu.kontoVersion()).isGreaterThan(gast.kontoVersion());
        assertThat(gaeste.finde(gast.id())).contains(neu);
    }

    @Test
    void veralteteVersionAendertNichts() {
        GastAnsicht gast = gaeste.erfassen(daten("Muster", "Anna", "anna@x.ch", EnumSet.of(Rolle.APERO),
                Sprache.DE));
        GastAnsicht erste = gaeste.aendern(gast.id(), gast.haushaltVersion(), gast.kontoVersion(),
                daten("Muster", "Anna", "anna@x.ch", EnumSet.of(Rolle.APERO, Rolle.FERIEN), Sprache.DE));

        // Formular mit den alten Versionen: Haushalt aktuell, Konto veraltet und umgekehrt.
        assertThatThrownBy(() -> gaeste.aendern(gast.id(), erste.haushaltVersion(), gast.kontoVersion(),
                daten("Neu", "Anna", "anna@x.ch", EnumSet.of(Rolle.APERO), Sprache.EN)))
                .isInstanceOf(GastKonfliktException.class);
        GastAnsicht namen = gaeste.aendern(gast.id(), erste.haushaltVersion(), erste.kontoVersion(),
                daten("Zweite", "Anna", "anna@x.ch", EnumSet.of(Rolle.APERO, Rolle.FERIEN), Sprache.DE));
        assertThatThrownBy(() -> gaeste.aendern(gast.id(), erste.haushaltVersion(), namen.kontoVersion(),
                daten("Dritte", "Anna", "anna@x.ch", EnumSet.of(Rolle.APERO), Sprache.EN)))
                .isInstanceOf(GastKonfliktException.class);

        assertThat(gaeste.finde(gast.id())).contains(namen);
    }

    @Test
    void aendernAufVergebeneEmailWirdAbgelehnt() {
        gaeste.erfassen(daten("Muster", "Anna", "anna@x.ch", EnumSet.of(Rolle.APERO), Sprache.DE));
        GastAnsicht beat = gaeste.erfassen(daten("Beispiel", "Beat", "beat@x.ch", EnumSet.of(Rolle.APERO),
                Sprache.DE));

        assertThatThrownBy(() -> gaeste.aendern(beat.id(), beat.haushaltVersion(), beat.kontoVersion(),
                daten("Beispiel", "Beat", "ANNA@x.ch", EnumSet.of(Rolle.APERO), Sprache.DE)))
                .isInstanceOf(EmailVergebenException.class);
        // Eigene E-Mail in anderer Schreibweise ist erlaubt.
        assertThat(gaeste.aendern(beat.id(), beat.haushaltVersion(), beat.kontoVersion(),
                daten("Beispiel", "Beat", "BEAT@x.ch", EnumSet.of(Rolle.APERO), Sprache.DE)).email())
                .isEqualTo("beat@x.ch");
    }

    @Test
    void unbekannterGast() {
        assertThat(gaeste.finde(999_999)).isEmpty();
        assertThatThrownBy(() -> gaeste.aendern(999_999, 0, 0,
                daten("X", "Y", "x@y.ch", EnumSet.of(Rolle.APERO), Sprache.DE)))
                .isInstanceOf(GastNichtGefundenException.class);
    }

    @Test
    void kontoVerwaltungPrueftEingaben() {
        assertThatThrownBy(() -> konten.anlegen(new KontoDaten("x@y.ch", Set.of(), Sprache.DE)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> konten.anlegen(new KontoDaten(Testdaten.ADMIN_EMAIL, Set.of(Rolle.APERO),
                Sprache.DE))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> konten.aendern(999_999, 0, new KontoDaten("x@y.ch", Set.of(Rolle.APERO),
                Sprache.DE))).isInstanceOf(IllegalArgumentException.class);
        assertThat(konten.emailVergeben(" ", null)).isFalse();
        assertThat(konten.fuer(List.of(999_999L))).isEmpty();
    }

    // -------------------------------------------- Sperren, Reaktivieren, Loeschen

    @Test
    void sperrenUndReaktivierenMitZaehler(CapturedOutput ausgabe) {
        GastAnsicht gast = gaeste.erfassen(daten("Muster", "Anna", "anna@x.ch", EnumSet.of(Rolle.APERO),
                Sprache.DE));
        assertThat(gast.gesperrt()).isFalse();

        GastAnsicht gesperrt = gaeste.sperren(gast.id());
        assertThat(gesperrt.gesperrt()).isTrue();
        assertThat(kontoSpalte(gast.id(), "gesperrt", Boolean.class)).isTrue();
        // Doppelt sperren: bleibt gesperrt, kein Fehler.
        assertThat(gaeste.sperren(gast.id()).gesperrt()).isTrue();

        GaesteListe liste = gaeste.liste(GaesteFilter.GESPERRT, "", Sortierung.HAUSHALT, Richtung.AUF);
        assertThat(liste.gaeste()).extracting(GastAnsicht::id).containsExactly(gast.id());
        assertThat(liste.anzahl(GaesteFilter.GESPERRT)).isEqualTo(1);

        jdbc.update("UPDATE konto SET fehlversuche = 4 WHERE id = (SELECT konto_id FROM haushalt WHERE id = ?)",
                gast.id());
        GastAnsicht reaktiviert = gaeste.reaktivieren(gast.id());
        assertThat(reaktiviert.gesperrt()).isFalse();
        assertThat(kontoSpalte(gast.id(), "gesperrt", Boolean.class)).isFalse();
        assertThat(kontoSpalte(gast.id(), "fehlversuche", Integer.class)).isZero();
        assertThat(gaeste.reaktivieren(gast.id()).gesperrt()).as("idempotent").isFalse();
        assertThat(gaeste.liste(GaesteFilter.GESPERRT, "", Sortierung.HAUSHALT, Richtung.AUF).gaeste()).isEmpty();
        assertThat(ausgabe.getAll()).doesNotContainIgnoringCase("anna@x.ch").doesNotContain("Muster");
    }

    @Test
    void gesperrteSortierenAlsGesperrt() {
        GastAnsicht anna = gaeste.erfassen(daten("Muster", "Anna", "anna@x.ch", EnumSet.of(Rolle.APERO),
                Sprache.DE));
        gaeste.erfassen(daten("Beispiel", "Beat", "beat@x.ch", EnumSet.of(Rolle.APERO), Sprache.DE));
        gaeste.sperren(anna.id());

        // "GESPERRT" vor "NICHT_EINGELADEN", unabhaengig vom Namen.
        assertThat(gaeste.liste(GaesteFilter.ALLE, "", Sortierung.EINLADUNG, Richtung.AUF).gaeste())
                .extracting(GastAnsicht::vorname).containsExactly("Anna", "Beat");
        assertThat(gaeste.liste(GaesteFilter.ALLE, "", Sortierung.EINLADUNG, Richtung.AB).gaeste())
                .extracting(GastAnsicht::vorname).containsExactly("Beat", "Anna");
    }

    @Test
    void loeschenEntferntHaushaltKontoUndRollenNachDemEvent(CapturedOutput ausgabe) {
        GastAnsicht gast = gaeste.erfassen(daten("Muster", "Anna", "anna@x.ch",
                EnumSet.of(Rolle.APERO, Rolle.HOCHZEIT), Sprache.DE));
        long kontoId = kontoId(gast.id());
        gaeste.erfassen(daten("Beispiel", "Beat", "beat@x.ch", EnumSet.of(Rolle.APERO), Sprache.DE));

        gaeste.loeschen(gast.id());

        assertThat(zuhoerer.empfangen).containsExactly(new KontoWirdGeloescht(kontoId));
        assertThat(zuhoerer.haushaltBeimEvent).as("Event kommt vor dem Loeschen").isEqualTo(1);
        assertThat(gaeste.finde(gast.id())).isEmpty();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM konto WHERE id = ?", Long.class, kontoId)).isZero();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM konto_rolle WHERE konto_id = ?", Long.class, kontoId))
                .isZero();
        assertThat(anzahl("haushalt")).isEqualTo(1);
        assertThat(gaeste.liste(GaesteFilter.ALLE, "", Sortierung.HAUSHALT, Richtung.AUF).gaeste())
                .extracting(GastAnsicht::vorname).containsExactly("Beat");
        assertThatThrownBy(() -> gaeste.loeschen(gast.id())).isInstanceOf(GastNichtGefundenException.class);
        assertThat(ausgabe.getAll()).doesNotContainIgnoringCase("anna@x.ch").doesNotContain("Muster");
    }

    @Test
    void werfenderListenerVerhindertDasLoeschen() {
        GastAnsicht gast = gaeste.erfassen(daten("Muster", "Anna", "anna@x.ch", EnumSet.of(Rolle.APERO),
                Sprache.DE));
        long kontoId = kontoId(gast.id());
        zuhoerer.werfen = true;

        assertThatThrownBy(() -> gaeste.loeschen(gast.id())).isInstanceOf(IllegalStateException.class)
                .hasMessage("Listener wirft");

        assertThat(gaeste.finde(gast.id())).isPresent();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM konto_rolle WHERE konto_id = ?", Long.class, kontoId))
                .isOne();
    }

    @Test
    void unbekannterGastBeiAktionen() {
        assertThatThrownBy(() -> gaeste.sperren(999_999)).isInstanceOf(GastNichtGefundenException.class);
        assertThatThrownBy(() -> gaeste.reaktivieren(999_999)).isInstanceOf(GastNichtGefundenException.class);
        assertThatThrownBy(() -> gaeste.loeschen(999_999)).isInstanceOf(GastNichtGefundenException.class);
        assertThat(zuhoerer.empfangen).isEmpty();
        assertThatThrownBy(() -> konten.sperren(999_999)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> konten.reaktivieren(999_999)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> konten.loeschen(999_999)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void adminKontoKannWederGesperrtNochGeloeschtWerden() {
        long adminId = jdbc.queryForObject("SELECT id FROM konto WHERE email = ?", Long.class, Testdaten.ADMIN_EMAIL);

        assertThatThrownBy(() -> konten.sperren(adminId)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> konten.loeschen(adminId)).isInstanceOf(IllegalArgumentException.class);

        assertThat(jdbc.queryForObject("SELECT gesperrt FROM konto WHERE id = ?", Boolean.class, adminId)).isFalse();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM konto_rolle WHERE konto_id = ?", Long.class, adminId))
                .isOne();
    }

    @Test
    @WithMockUser(roles = "HOCHZEIT")
    void aktionenNurFuerAdministrator() {
        assertThatThrownBy(() -> gaeste.sperren(1)).isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> gaeste.reaktivieren(1)).isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> gaeste.loeschen(1)).isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> konten.sperren(1)).isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> konten.reaktivieren(1)).isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> konten.loeschen(1)).isInstanceOf(AccessDeniedException.class);
    }

    // ------------------------------------------------------------------- Liste

    @Test
    void listeFiltertSuchtUndSortiert() {
        gaeste.erfassen(daten("Muster", "Anna", "zora@x.ch", EnumSet.of(Rolle.APERO), Sprache.FR));
        gaeste.erfassen(daten("Ämmerli", "Beat", "beat@x.ch", EnumSet.of(Rolle.HOCHZEIT), Sprache.DE));
        gaeste.erfassen(daten("mustermann", "Carla", "carla@x.ch", EnumSet.of(Rolle.FERIEN), Sprache.IT));

        GaesteListe alle = gaeste.liste(GaesteFilter.ALLE, "", Sortierung.HAUSHALT, Richtung.AUF);
        assertThat(alle.gaeste()).extracting(GastAnsicht::name).containsExactly("Ämmerli", "Muster", "mustermann");
        assertThat(alle.gaeste()).extracting(GastAnsicht::email).doesNotContain(Testdaten.ADMIN_EMAIL);
        assertThat(alle.anzahl(GaesteFilter.ALLE)).isEqualTo(3);
        assertThat(alle.anzahl(GaesteFilter.NICHT_EINGELADEN)).isEqualTo(3);
        assertThat(alle.anzahl(GaesteFilter.GESPERRT)).isZero();

        assertThat(gaeste.liste(GaesteFilter.ALLE, "", Sortierung.HAUSHALT, Richtung.AB).gaeste())
                .extracting(GastAnsicht::name).containsExactly("mustermann", "Muster", "Ämmerli");
        assertThat(gaeste.liste(GaesteFilter.ALLE, "", Sortierung.EMAIL, Richtung.AUF).gaeste())
                .extracting(GastAnsicht::email).containsExactly("beat@x.ch", "carla@x.ch", "zora@x.ch");
        assertThat(gaeste.liste(GaesteFilter.ALLE, "", Sortierung.SPRACHE, Richtung.AB).gaeste())
                .extracting(GastAnsicht::sprache).containsExactly(Sprache.IT, Sprache.FR, Sprache.DE);
        assertThat(gaeste.liste(GaesteFilter.ALLE, "", Sortierung.EINLADUNG, Richtung.AUF).gaeste()).hasSize(3);

        GaesteListe gesucht = gaeste.liste(GaesteFilter.NICHT_EINGELADEN, " MUS ", Sortierung.HAUSHALT, Richtung.AUF);
        assertThat(gesucht.gaeste()).extracting(GastAnsicht::vorname).containsExactly("Anna", "Carla");
        assertThat(gesucht.anzahl(GaesteFilter.ALLE)).as("Tab-Zahlen ohne Suche").isEqualTo(3);
        assertThat(gaeste.liste(GaesteFilter.ALLE, "BEAT@", Sortierung.HAUSHALT, Richtung.AUF).gaeste())
                .extracting(GastAnsicht::vorname).containsExactly("Beat");
        assertThat(gaeste.liste(GaesteFilter.ALLE, "anna muster", Sortierung.HAUSHALT, Richtung.AUF).gaeste())
                .hasSize(1);
        assertThat(gaeste.liste(GaesteFilter.GESPERRT, "", Sortierung.HAUSHALT, Richtung.AUF).gaeste()).isEmpty();
        assertThat(gaeste.anzahl()).isEqualTo(3);
    }

    @Test
    void parameterMitStandardwerten() {
        assertThat(GaesteFilter.von("nicht-eingeladen")).isEqualTo(GaesteFilter.NICHT_EINGELADEN);
        assertThat(GaesteFilter.von("quatsch")).isEqualTo(GaesteFilter.ALLE);
        assertThat(GaesteFilter.von(null)).isEqualTo(GaesteFilter.ALLE);
        assertThat(Sortierung.von("email")).isEqualTo(Sortierung.EMAIL);
        assertThat(Sortierung.von("x")).isEqualTo(Sortierung.HAUSHALT);
        assertThat(Richtung.von("ab")).isEqualTo(Richtung.AB);
        assertThat(Richtung.von("x")).isEqualTo(Richtung.AUF);
    }

    private long kontoId(long haushaltId) {
        return jdbc.queryForObject("SELECT konto_id FROM haushalt WHERE id = ?", Long.class, haushaltId);
    }

    private <T> T kontoSpalte(long haushaltId, String spalte, Class<T> typ) {
        return jdbc.queryForObject("SELECT " + spalte + " FROM konto WHERE id = ?", typ, kontoId(haushaltId));
    }

    /** Test-Listener auf {@link KontoWirdGeloescht}, laeuft synchron in der Transaktion des Loeschens. */
    private final class Zuhoerer implements ApplicationListener<ApplicationEvent> {

        final List<KontoWirdGeloescht> empfangen = new ArrayList<>();
        long haushaltBeimEvent = -1;
        boolean werfen;

        @Override
        public void onApplicationEvent(ApplicationEvent ereignis) {
            if (ereignis instanceof PayloadApplicationEvent<?> p && p.getPayload() instanceof KontoWirdGeloescht e) {
                empfangen.add(e);
                haushaltBeimEvent = jdbc.queryForObject(
                        "SELECT COUNT(*) FROM haushalt WHERE konto_id = ?", Long.class, e.kontoId());
                if (werfen) {
                    throw new IllegalStateException("Listener wirft");
                }
            }
        }
    }

    private long anzahl(String tabelle) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM " + tabelle, Long.class);
    }

    private static GastDaten daten(String name, String vorname, String email, Set<Rolle> rollen, Sprache sprache) {
        return new GastDaten(name, vorname, email, rollen, sprache);
    }
}
