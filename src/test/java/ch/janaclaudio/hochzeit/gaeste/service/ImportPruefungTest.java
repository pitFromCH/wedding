package ch.janaclaudio.hochzeit.gaeste.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.entry;

import ch.janaclaudio.hochzeit.common.Rolle;
import ch.janaclaudio.hochzeit.common.Sprache;
import ch.janaclaudio.hochzeit.gaeste.service.ImportDateiLeser.Rohzeile;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;

/** Zeilenpruefung des Imports (Story 2.3): alle Gruende pro Zeile, Duplikate, Rollen und Sprache. */
class ImportPruefungTest {

    private static final ValidatorFactory FABRIK = Validation.buildDefaultValidatorFactory();
    private static final Validator VALIDATOR = FABRIK.getValidator();
    private static final String P = ImportFehler.PRAEFIX;

    /** In der App schon vergeben (normalisiert). */
    private final Set<String> vergeben = Set.of("admin@example.ch", "alt@example.ch");

    @AfterAll
    static void schliessen() {
        FABRIK.close();
    }

    private ImportVorschau pruefe(Rohzeile... zeilen) {
        return new ImportPruefung(VALIDATOR, vergeben::contains).pruefen("gaeste.xlsx", List.of(zeilen));
    }

    private static Rohzeile zeile(int nr, String email, String rollen, String sprache) {
        return new Rohzeile(nr, "Muster", "Anna", email, rollen, sprache);
    }

    private static List<String> gruende(ImportZeile zeile) {
        return zeile.fehler().stream()
                .map(f -> f.schluessel().substring(P.length()) + f.argumente())
                .toList();
    }

    @Test
    void gueltigeZeileMitRollenOhneAkzenteUndSprache() {
        ImportZeile zeile = pruefe(zeile(2, "Anna@Example.ch", "Hochzeit, apéro ,WUNSCHLISTE,", "fr"))
                .zeilen().getFirst();

        assertThat(zeile.gueltig()).isTrue();
        assertThat(zeile.rollen()).containsExactly(Rolle.APERO, Rolle.HOCHZEIT, Rolle.WUNSCHLISTE);
        assertThat(zeile.sprache()).isEqualTo(Sprache.FR);
        assertThat(zeile.daten()).isEqualTo(new GastDaten("Muster", "Anna", "Anna@Example.ch",
                Set.of(Rolle.APERO, Rolle.HOCHZEIT, Rolle.WUNSCHLISTE), Sprache.FR));
        assertThat(zeile.toString()).doesNotContain("Muster", "Anna", "example");
    }

    @Test
    void leereSpracheErgibtDeutsch() {
        assertThat(pruefe(zeile(2, "a@b.ch", "Ferien", "")).zeilen().getFirst().sprache()).isEqualTo(Sprache.DE);
        assertThat(ImportPruefung.sprache(" en ")).isEqualTo(Sprache.EN);
        assertThat(ImportPruefung.sprache("Deutsch")).isNull();
    }

    @Test
    void rolleOhneAkzente() {
        assertThat(ImportPruefung.rolle("Apéro")).contains(Rolle.APERO);
        assertThat(ImportPruefung.rolle("ÀPÉRO")).contains(Rolle.APERO);
        assertThat(ImportPruefung.rolle("Brunch")).isEmpty();
    }

    @Test
    void alleGruendeProZeileInFesterReihenfolge() {
        Rohzeile roh = new Rohzeile(5, "", "x".repeat(101), "keine-mail", "Brunch, Hochzeit, Party", "ES");

        ImportZeile zeile = pruefe(roh).zeilen().getFirst();

        assertThat(zeile.gueltig()).isFalse();
        assertThat(gruende(zeile)).containsExactly("name.leer[]", "vorname.zu-lang[]", "email.ungueltig[]",
                "rolle.unbekannt[Brunch]", "rolle.unbekannt[Party]", "sprache[ES]");
    }

    @Test
    void fehlendeWerte() {
        ImportZeile zeile = pruefe(new Rohzeile(2, "Muster", "", "", "", "")).zeilen().getFirst();

        assertThat(gruende(zeile)).containsExactly("vorname.leer[]", "email.leer[]", "rolle.leer[]");
    }

    @Test
    void zuLangeEmail() {
        String lang = "a".repeat(64) + "@" + "b".repeat(63) + "." + "c".repeat(63) + "." + "d".repeat(63) + ".ch";

        assertThat(gruende(pruefe(zeile(2, lang, "Ferien", "")).zeilen().getFirst())).contains("email.zu-lang[]");
    }

    @Test
    void administratorNurEinzeln() {
        assertThat(gruende(pruefe(zeile(2, "a@b.ch", "Hochzeit, Administrator", "DE")).zeilen().getFirst()))
                .containsExactly("rolle.administrator[]");
        assertThat(gruende(pruefe(zeile(2, "a@b.ch", "administrator", "DE")).zeilen().getFirst()))
                .containsExactly("rolle.administrator[]");
    }

    @Test
    void doppeltInDerDateiUndSchonErfasst() {
        ImportVorschau vorschau = pruefe(
                zeile(2, "anna@example.ch", "Hochzeit", ""),
                zeile(3, " ADMIN@example.CH ", "Hochzeit", ""),
                zeile(6, "Anna@Example.ch", "Hochzeit", ""),
                zeile(7, "anna@example.ch ", "Hochzeit", ""));

        assertThat(vorschau.zeilen()).extracting(ImportPruefungTest::gruende).containsExactly(
                List.of(),
                List.of("email.erfasst[]"),
                List.of("email.doppelt[2]"),
                List.of("email.doppelt[2]"));
        assertThat(vorschau.anzahlGueltig()).isEqualTo(1);
        assertThat(vorschau.anzahlFehler()).isEqualTo(3);
        assertThat(vorschau.gueltigeZeilen()).extracting(ImportZeile::zeile).containsExactly(2);
        assertThat(vorschau.fehlerZeilen()).extracting(ImportZeile::zeile).containsExactly(3, 6, 7);
    }

    @Test
    void anzahlProSpracheNurGueltigeZeilen() {
        ImportVorschau vorschau = pruefe(
                zeile(2, "a@x.ch", "Hochzeit", "fr"),
                zeile(3, "b@x.ch", "Hochzeit", ""),
                zeile(4, "c@x.ch", "Hochzeit", "DE"),
                zeile(5, "d@x.ch", "Brunch", "IT"));

        assertThat(vorschau.anzahlProSprache())
                .containsExactly(entry(Sprache.DE, 2L), entry(Sprache.FR, 1L), entry(Sprache.IT, 0L),
                        entry(Sprache.EN, 0L));
        assertThat(vorschau.toString()).isEqualTo("ImportVorschau[zeilen=4, gueltig=3]");
    }

    @Test
    void ungueltigeZeileHatKeineGastdaten() {
        ImportZeile zeile = pruefe(zeile(2, "", "Hochzeit", "")).zeilen().getFirst();

        assertThatThrownBy(zeile::daten).isInstanceOf(IllegalStateException.class);
    }
}
