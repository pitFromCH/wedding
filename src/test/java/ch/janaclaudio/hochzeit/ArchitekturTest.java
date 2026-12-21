package ch.janaclaudio.hochzeit;

import static com.tngtech.archunit.base.DescribedPredicate.and;
import static com.tngtech.archunit.base.DescribedPredicate.or;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAPackage;
import static com.tngtech.archunit.core.domain.properties.CanBeAnnotated.Predicates.annotatedWith;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;
import static org.assertj.core.api.Assertions.assertThat;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchRule;
import jakarta.persistence.Embeddable;
import jakarta.persistence.Entity;
import jakarta.persistence.MappedSuperclass;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Architekturregeln des modularen Monolithen (AR-1, AR-2). Ein Verstoss bricht den Build.
 *
 * <p>Die Regeln sind auf ein Basispaket parametrisiert, damit sie sowohl gegen den
 * Produktivcode als auch gegen absichtlich fehlerhafte Fixtures
 * ({@code ch.janaclaudio.archfixture}) geprueft werden koennen.
 */
class ArchitekturTest {

    static final String BASIS = "ch.janaclaudio.hochzeit";

    static final List<String> FACHBEREICHE = List.of(
            "zugang", "gaeste", "rueckmeldung", "wunschliste", "versand", "fotos", "inhalte", "dashboard");

    private static final JavaClasses PRODUKTIV = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages(BASIS);

    // ---------------------------------------------------------------- Regeln

    /** {@code web} greift nie direkt auf ein {@code repository} zu. */
    static ArchRule webNichtAufRepository(String basis) {
        return noClasses().that().resideInAPackage(basis + "..web..")
                .should().dependOnClassesThat().resideInAPackage(basis + "..repository..")
                .as("web darf nicht auf repository zugreifen")
                .allowEmptyShould(true);
    }

    /** {@code service} greift nie auf {@code web} zu. */
    static ArchRule serviceNichtAufWeb(String basis) {
        return noClasses().that().resideInAPackage(basis + "..service..")
                .should().dependOnClassesThat().resideInAPackage(basis + "..web..")
                .as("service darf nicht auf web zugreifen")
                .allowEmptyShould(true);
    }

    /** {@code repository} greift nie auf {@code service} zu. */
    static ArchRule repositoryNichtAufService(String basis) {
        return noClasses().that().resideInAPackage(basis + "..repository..")
                .should().dependOnClassesThat().resideInAPackage(basis + "..service..")
                .as("repository darf nicht auf service zugreifen")
                .allowEmptyShould(true);
    }

    /** {@code repository} greift nie auf {@code web} zu. */
    static ArchRule repositoryNichtAufWeb(String basis) {
        return noClasses().that().resideInAPackage(basis + "..repository..")
                .should().dependOnClassesThat().resideInAPackage(basis + "..web..")
                .as("repository darf nicht auf web zugreifen")
                .allowEmptyShould(true);
    }

    /** Nur Klassen des eigenen Bereichs nutzen dessen {@code repository}. */
    static List<ArchRule> keineFremdenRepositories(String basis) {
        List<ArchRule> regeln = new ArrayList<>();
        for (String bereich : FACHBEREICHE) {
            String paket = basis + "." + bereich;
            regeln.add(noClasses().that().resideOutsideOfPackage(paket + "..")
                    .should().dependOnClassesThat().resideInAPackage(paket + ".repository..")
                    .as("nur " + bereich + " darf " + bereich + ".repository nutzen")
                    .allowEmptyShould(true));
        }
        return regeln;
    }

    /**
     * Persistenztypen eines Bereichs ({@code @Entity}, {@code @Embeddable}, {@code @MappedSuperclass})
     * werden ausserhalb des Bereichs nie verwendet (nur IDs/DTOs).
     */
    static List<ArchRule> keineFremdenEntities(String basis) {
        List<ArchRule> regeln = new ArrayList<>();
        for (String bereich : FACHBEREICHE) {
            String paket = basis + "." + bereich;
            regeln.add(noClasses().that().resideOutsideOfPackage(paket + "..")
                    .should().dependOnClassesThat(and(resideInAPackage(paket + ".."), or(
                            annotatedWith(Entity.class),
                            annotatedWith(Embeddable.class),
                            annotatedWith(MappedSuperclass.class))))
                    .as("nur " + bereich + " darf Entities von " + bereich + " nutzen")
                    .allowEmptyShould(true));
        }
        return regeln;
    }

    /** {@code common} kennt keinen Fachbereich. */
    static ArchRule commonOhneFachbereich(String basis) {
        String[] bereiche = FACHBEREICHE.stream().map(b -> basis + "." + b + "..").toArray(String[]::new);
        return noClasses().that().resideInAPackage(basis + ".common..")
                .should().dependOnClassesThat().resideInAnyPackage(bereiche)
                .as("common darf keinen Fachbereich importieren")
                .allowEmptyShould(true);
    }

    /** JavaMail und Spring Mail nur im Bereich {@code versand} (Story 3.1). */
    static ArchRule mailNurInVersand(String basis) {
        return noClasses().that().resideOutsideOfPackage(basis + ".versand..")
                .should().dependOnClassesThat().resideInAnyPackage("jakarta.mail..", "org.springframework.mail..")
                .as("nur versand darf JavaMail und Spring Mail nutzen")
                .allowEmptyShould(true);
    }

    /** {@code versand} haengt von keinem anderen Fachbereich ab (nur {@code zugang/gaeste -> versand}). */
    static ArchRule versandOhneFachbereich(String basis) {
        String[] andere = FACHBEREICHE.stream()
                .filter(b -> !b.equals("versand"))
                .map(b -> basis + "." + b + "..")
                .toArray(String[]::new);
        return noClasses().that().resideInAPackage(basis + ".versand..")
                .should().dependOnClassesThat().resideInAnyPackage(andere)
                .as("versand darf keinen anderen Fachbereich importieren")
                .allowEmptyShould(true);
    }

    /** Zwischen den Bereichen (inkl. common) gibt es keine Zyklen. */
    static ArchRule bereicheZyklenfrei(String basis) {
        return slices().matching(basis + ".(*)..")
                .should().beFreeOfCycles()
                .as("Bereiche sind zyklenfrei")
                .allowEmptyShould(true);
    }

    static ArchRule regelFuer(List<ArchRule> regeln, String beschreibung) {
        return regeln.stream()
                .filter(regel -> regel.getDescription().equals(beschreibung))
                .findFirst()
                .orElseThrow(() -> new AssertionError("Regel nicht gefunden: " + beschreibung));
    }

    // ------------------------------------------------- Pruefung Produktivcode

    /** Die Fachbereiche der Regeln sind genau die realen Pakete unter BASIS (kein leerer Import). */
    @Test
    void fachbereicheEntsprechenDenPaketen() {
        Set<String> pakete = PRODUKTIV.stream()
                .map(klasse -> klasse.getPackageName())
                .filter(paket -> paket.startsWith(BASIS + "."))
                .map(paket -> paket.substring(BASIS.length() + 1).split("\\.")[0])
                .filter(segment -> !segment.equals("common"))
                .collect(Collectors.toSet());
        assertThat(pakete).containsExactlyInAnyOrderElementsOf(FACHBEREICHE);
    }

    @Test
    void serviceGreiftNichtAufWebZu() {
        serviceNichtAufWeb(BASIS).check(PRODUKTIV);
    }

    @Test
    void repositoryGreiftNichtAufServiceZu() {
        repositoryNichtAufService(BASIS).check(PRODUKTIV);
    }

    @Test
    void repositoryGreiftNichtAufWebZu() {
        repositoryNichtAufWeb(BASIS).check(PRODUKTIV);
    }

    @Test
    void webGreiftNichtAufRepositoryZu() {
        webNichtAufRepository(BASIS).check(PRODUKTIV);
    }

    @Test
    void keinZugriffAufFremdeRepositories() {
        keineFremdenRepositories(BASIS).forEach(regel -> regel.check(PRODUKTIV));
    }

    @Test
    void keinZugriffAufFremdeEntities() {
        keineFremdenEntities(BASIS).forEach(regel -> regel.check(PRODUKTIV));
    }

    @Test
    void commonImportiertKeinenFachbereich() {
        commonOhneFachbereich(BASIS).check(PRODUKTIV);
    }

    @Test
    void keineZyklenZwischenBereichen() {
        bereicheZyklenfrei(BASIS).check(PRODUKTIV);
    }

    @Test
    void mailNurImVersand() {
        mailNurInVersand(BASIS).check(PRODUKTIV);
    }

    @Test
    void versandKenntKeinenFachbereich() {
        versandOhneFachbereich(BASIS).check(PRODUKTIV);
    }

    // ------------------------------------- Nachweis: Regeln erkennen Verstoesse

    /** Prueft, dass jede Regel einen absichtlich eingebauten Verstoss erkennt. */
    @Nested
    class RegelnErkennenVerstoesse {

        private static final String FIXTURE = "ch.janaclaudio.archfixture";

        private final JavaClasses fixtures = new ClassFileImporter().importPackages(FIXTURE);

        @Test
        void webAufRepository() {
            assertThat(webNichtAufRepository(FIXTURE).evaluate(fixtures).hasViolation()).isTrue();
        }

        @Test
        void serviceAufWeb() {
            assertThat(serviceNichtAufWeb(FIXTURE).evaluate(fixtures).hasViolation()).isTrue();
        }

        @Test
        void repositoryAufService() {
            assertThat(repositoryNichtAufService(FIXTURE).evaluate(fixtures).hasViolation()).isTrue();
        }

        @Test
        void repositoryAufWeb() {
            assertThat(repositoryNichtAufWeb(FIXTURE).evaluate(fixtures).hasViolation()).isTrue();
        }

        @Test
        void fremdesRepository() {
            ArchRule gaeste = regelFuer(keineFremdenRepositories(FIXTURE), "nur gaeste darf gaeste.repository nutzen");
            assertThat(gaeste.evaluate(fixtures).hasViolation()).isTrue();
        }

        @Test
        void fremdeEntity() {
            ArchRule gaeste = regelFuer(keineFremdenEntities(FIXTURE), "nur gaeste darf Entities von gaeste nutzen");
            assertThat(gaeste.evaluate(fixtures).hasViolation()).isTrue();
        }

        @Test
        void fremdesEmbeddable() {
            ArchRule gaeste = regelFuer(keineFremdenEntities(FIXTURE), "nur gaeste darf Entities von gaeste nutzen");
            JavaClasses nurEmbeddable = new ClassFileImporter().importClasses(
                    ch.janaclaudio.archfixture.inhalte.web.AdresseController.class,
                    ch.janaclaudio.archfixture.gaeste.Adresse.class);
            assertThat(gaeste.evaluate(nurEmbeddable).hasViolation()).isTrue();
        }

        @Test
        void fremderMappedSuperclass() {
            ArchRule gaeste = regelFuer(keineFremdenEntities(FIXTURE), "nur gaeste darf Entities von gaeste nutzen");
            JavaClasses nurMappedSuperclass = new ClassFileImporter().importClasses(
                    ch.janaclaudio.archfixture.inhalte.web.BasisController.class,
                    ch.janaclaudio.archfixture.gaeste.Basis.class);
            assertThat(gaeste.evaluate(nurMappedSuperclass).hasViolation()).isTrue();
        }

        @Test
        void commonImportiertFachbereich() {
            assertThat(commonOhneFachbereich(FIXTURE).evaluate(fixtures).hasViolation()).isTrue();
        }

        @Test
        void mailAusserhalbVonVersand() {
            assertThat(mailNurInVersand(FIXTURE).evaluate(fixtures).hasViolation()).isTrue();
            JavaClasses nurVersand = new ClassFileImporter().importClasses(
                    ch.janaclaudio.archfixture.versand.service.OutboxService.class);
            assertThat(mailNurInVersand(FIXTURE).evaluate(nurVersand).hasViolation()).isFalse();
        }

        @Test
        void versandAufFachbereich() {
            assertThat(versandOhneFachbereich(FIXTURE).evaluate(fixtures).hasViolation()).isTrue();
        }

        @Test
        void zyklusZwischenBereichen() {
            assertThat(bereicheZyklenfrei(FIXTURE).evaluate(fixtures).hasViolation()).isTrue();
        }
    }
}
