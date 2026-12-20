package ch.janaclaudio.hochzeit.gaeste;

import static ch.janaclaudio.hochzeit.testbasis.Importdateien.KOPF;
import static ch.janaclaudio.hochzeit.testbasis.Importdateien.datei;
import static ch.janaclaudio.hochzeit.testbasis.Importdateien.xlsx;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ch.janaclaudio.hochzeit.common.Rolle;
import ch.janaclaudio.hochzeit.common.Sprache;
import ch.janaclaudio.hochzeit.gaeste.service.GaesteImport;
import ch.janaclaudio.hochzeit.gaeste.service.GaesteVerwaltung;
import ch.janaclaudio.hochzeit.gaeste.service.GastDaten;
import ch.janaclaudio.hochzeit.gaeste.service.ImportErgebnis;
import ch.janaclaudio.hochzeit.gaeste.service.ImportFehler;
import ch.janaclaudio.hochzeit.gaeste.service.ImportVorschau;
import ch.janaclaudio.hochzeit.gaeste.service.ImportZeile;
import ch.janaclaudio.hochzeit.testbasis.Testdaten;
import java.io.ByteArrayInputStream;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.test.context.support.WithMockUser;

/**
 * Gaeste-Import (Story 2.3) gegen eine echte Datenbank: Pruefen speichert nichts, Uebernehmen legt
 * gueltige Zeilen in einer Transaktion an und ueberspringt inzwischen vergebene Adressen; laeuft
 * ueber {@link GaesteImportMariaDbIT} und {@link GaesteImportPostgresIT} auf beiden DBs.
 */
@WithMockUser(roles = "ADMINISTRATOR")
@ExtendWith(OutputCaptureExtension.class)
abstract class GaesteImportIT {

    @Autowired
    private GaesteImport importer;

    @Autowired
    private GaesteVerwaltung gaeste;

    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void leer() {
        Testdaten.leereGaeste(jdbc);
    }

    private ImportVorschau pruefe(String name, byte[] inhalt) {
        return importer.pruefen(name, new ByteArrayInputStream(inhalt));
    }

    @Test
    void csvAusExcelPruefenSpeichertNichtsUebernehmenLegtAn(CapturedOutput ausgabe) {
        ImportVorschau vorschau = pruefe("gaeste.csv", datei("excel-windows-1252.csv"));

        assertThat(vorschau.anzahlGueltig()).isEqualTo(3);
        assertThat(vorschau.zeilen()).extracting(ImportZeile::name).containsExactly("Müller", "Géraud", "Schär");
        assertThat(anzahl("haushalt")).as("vor dem Uebernehmen nichts gespeichert").isZero();
        assertThat(anzahl("konto")).isEqualTo(1);

        ImportErgebnis ergebnis = importer.uebernehmen(vorschau);

        assertThat(ergebnis).isEqualTo(new ImportErgebnis(3, 0));
        assertThat(jdbc.queryForList("SELECT name FROM haushalt ORDER BY name", String.class))
                .containsExactly("Géraud", "Müller", "Schär");
        assertThat(jdbc.queryForList("SELECT DISTINCT einladungsstatus FROM haushalt", String.class))
                .containsExactly("NICHT_EINGELADEN");
        Map<String, Object> zoe = jdbc.queryForMap(
                "SELECT k.id, k.sprache, k.passwort_hash FROM konto k WHERE k.email = 'zoe.geraud@example.ch'");
        assertThat(zoe.get("sprache")).isEqualTo("FR");
        assertThat(zoe.get("passwort_hash")).isNull();
        assertThat(jdbc.queryForList("SELECT r.rolle FROM konto_rolle r JOIN konto k ON k.id = r.konto_id "
                + "WHERE k.email = 'juerg.mueller@example.ch'", String.class))
                .containsExactlyInAnyOrder("APERO", "HOCHZEIT");
        assertThat(jdbc.queryForObject("SELECT sprache FROM konto WHERE email = 'baerbel@example.ch'", String.class))
                .isEqualTo("DE");
        assertThat(ausgabe.getAll()).doesNotContain("Müller", "Géraud", "juerg.mueller", "zoe.geraud");
    }

    @Test
    void xlsxGemischt() {
        ImportVorschau vorschau = pruefe("gaeste.xlsx", xlsx(KOPF,
                new String[] {"Muster", "Anna", "anna@example.ch", "DE", "x", "", "", ""},
                new String[] {"Beispiel", "Ben", "ben@example.ch", "DE", "", "", "", ""},
                new String[] {"Ohne", "Mail", "", "FR", "", "x", "", ""},
                new String[] {"Weiss", "Lea", "lea@example.ch", "fr", "", "x", "", ""},
                new String[] {"Muster", "Andi", "ANNA@example.ch", "IT", "", "x", "", ""}));

        assertThat(vorschau.anzahlGueltig()).isEqualTo(2);
        assertThat(vorschau.fehlerZeilen()).extracting(ImportZeile::zeile).containsExactly(3, 4, 6);
        assertThat(vorschau.fehlerZeilen()).flatExtracting(ImportZeile::fehler).containsExactly(
                new ImportFehler("admin.gaeste.import.grund.rolle.leer", List.of()),
                new ImportFehler("admin.gaeste.import.grund.email.leer", List.of()),
                new ImportFehler("admin.gaeste.import.grund.email.doppelt", List.of("2")));

        assertThat(importer.uebernehmen(vorschau)).isEqualTo(new ImportErgebnis(2, 3));
        assertThat(anzahl("haushalt")).isEqualTo(2);
    }

    @Test
    void zweiterImportMeldetSchonErfassteAdressen() {
        importer.uebernehmen(pruefe("gaeste.csv", datei("excel-windows-1252.csv")));

        ImportVorschau zweiter = pruefe("gaeste.csv", datei("excel-windows-1252.csv"));

        assertThat(zweiter.anzahlGueltig()).isZero();
        assertThat(zweiter.zeilen()).allSatisfy(z -> assertThat(z.fehler())
                .containsExactly(new ImportFehler("admin.gaeste.import.grund.email.erfasst", List.of())));
        assertThat(importer.uebernehmen(zweiter)).isEqualTo(new ImportErgebnis(0, 3));
        assertThat(anzahl("haushalt")).isEqualTo(3);
    }

    @Test
    void adminAdresseGiltAlsErfasst() {
        ImportVorschau vorschau = pruefe("a.xlsx", xlsx(KOPF,
                new String[] {"Admin", "Peter", Testdaten.ADMIN_EMAIL.toUpperCase(), "", "", "x", "", ""}));

        assertThat(vorschau.zeilen().getFirst().fehler())
                .containsExactly(new ImportFehler("admin.gaeste.import.grund.email.erfasst", List.of()));
    }

    @Test
    void administratorSpalteWirdIgnoriert() {
        ImportVorschau vorschau = pruefe("a.xlsx", xlsx(
                new String[] {"Name", "Vorname", "E-Mail", "Sprache", "Apéro", "Hochzeit", "Ferien", "Wunschliste",
                        "Administrator"},
                new String[] {"Muster", "Anna", "anna@example.ch", "", "", "x", "", "", "x"}));

        assertThat(importer.uebernehmen(vorschau)).isEqualTo(new ImportErgebnis(1, 0));
        assertThat(jdbc.queryForList("SELECT r.rolle FROM konto_rolle r JOIN konto k ON k.id = r.konto_id "
                + "WHERE k.email = 'anna@example.ch'", String.class)).containsExactly("HOCHZEIT");
    }

    @Test
    void nachtraeglichVergebeneAdresseWirdUebersprungen() {
        ImportVorschau vorschau = pruefe("gaeste.csv", datei("excel-windows-1252.csv"));
        gaeste.erfassen(new GastDaten("Anders", "Zoë", "ZOE.GERAUD@example.ch", Set.of(Rolle.FERIEN), Sprache.EN));

        assertThat(importer.uebernehmen(vorschau)).isEqualTo(new ImportErgebnis(2, 1));
        assertThat(anzahl("haushalt")).isEqualTo(3);
        assertThat(jdbc.queryForObject("SELECT name FROM haushalt h JOIN konto k ON k.id = h.konto_id "
                + "WHERE k.email = 'zoe.geraud@example.ch'", String.class)).isEqualTo("Anders");
    }

    @Test
    void fehlerBeimAnlegenRolltAllesZurueck() {
        ImportZeile gut = new ImportZeile(2, "Muster", "Anna", "anna@example.ch", List.of(Rolle.HOCHZEIT), "",
                Sprache.DE, List.of());
        ImportZeile zuLang = new ImportZeile(3, "x".repeat(101), "Ben", "ben@example.ch", List.of(Rolle.HOCHZEIT), "",
                Sprache.DE, List.of());

        assertThatThrownBy(() -> importer.uebernehmen(new ImportVorschau("a.csv", List.of(gut, zuLang))))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThat(anzahl("haushalt")).isZero();
        assertThat(anzahl("konto")).isEqualTo(1);
    }

    @Test
    @WithMockUser(roles = "HOCHZEIT")
    void nurFuerAdministrator() {
        assertThatThrownBy(() -> importer.pruefen("a.csv", new ByteArrayInputStream(new byte[0])))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> importer.uebernehmen(new ImportVorschau("a.csv", List.of())))
                .isInstanceOf(AccessDeniedException.class);
    }

    private long anzahl(String tabelle) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM " + tabelle, Long.class);
    }
}
