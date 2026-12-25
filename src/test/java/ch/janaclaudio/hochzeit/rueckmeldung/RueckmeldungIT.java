package ch.janaclaudio.hochzeit.rueckmeldung;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import ch.janaclaudio.hochzeit.common.Anlass;
import ch.janaclaudio.hochzeit.common.KontoBenutzer;
import ch.janaclaudio.hochzeit.common.Rolle;
import ch.janaclaudio.hochzeit.common.Sprache;
import ch.janaclaudio.hochzeit.gaeste.service.GaesteVerwaltung;
import ch.janaclaudio.hochzeit.gaeste.service.GastDaten;
import ch.janaclaudio.hochzeit.rueckmeldung.service.AnmeldeschlussVerwaltung;
import ch.janaclaudio.hochzeit.rueckmeldung.service.RueckmeldungEingabe;
import ch.janaclaudio.hochzeit.rueckmeldung.service.RueckmeldungGeschlossenException;
import ch.janaclaudio.hochzeit.rueckmeldung.service.RueckmeldungKonfliktException;
import ch.janaclaudio.hochzeit.rueckmeldung.service.RueckmeldungStand;
import ch.janaclaudio.hochzeit.rueckmeldung.service.RueckmeldungUngueltigException;
import ch.janaclaudio.hochzeit.rueckmeldung.service.RueckmeldungVerwaltung;
import ch.janaclaudio.hochzeit.testbasis.Testdaten;
import ch.janaclaudio.hochzeit.testbasis.UhrKontext.StellbareUhr;
import ch.janaclaudio.hochzeit.zugang.service.KontoWirdGeloescht;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Rueckmeldung speichern, sperren und loeschen (Stories 5.2 und 5.3) gegen eine echte Datenbank; laeuft ueber
 * {@link RueckmeldungMariaDbIT} und {@link RueckmeldungPostgresIT} auf beiden DBs.
 */
@ExtendWith(OutputCaptureExtension.class)
abstract class RueckmeldungIT {

    private static final Map<Anlass, Boolean> ZU_UND_AB = Map.of(Anlass.APERO, true, Anlass.HOCHZEIT, false);
    private static final Map<Anlass, Boolean> ALLES_AB = Map.of(Anlass.APERO, false, Anlass.HOCHZEIT, false);

    @Autowired
    private RueckmeldungVerwaltung rueckmeldungen;

    @Autowired
    private AnmeldeschlussVerwaltung anmeldeschluss;

    @Autowired
    private StellbareUhr uhr;

    @Autowired
    private GaesteVerwaltung gaeste;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private PlatformTransactionManager transaktionen;

    @Autowired
    private ApplicationEventPublisher ereignisse;

    private long haushaltId;
    private long kontoId;

    @BeforeEach
    void gast() {
        uhr.stelle(Instant.parse("2026-12-25T10:00:00Z"));
        Testdaten.ohneAnmeldeschluss(jdbc);
        Testdaten.leereGaeste(jdbc);
        haushaltId = neuerGast("anna@x.ch");
        kontoId = kontoVon(haushaltId);
        anmelden(kontoId, Rolle.APERO, Rolle.HOCHZEIT);
    }

    @AfterEach
    void aufraeumen() {
        SecurityContextHolder.clearContext();
        Testdaten.ohneAnmeldeschluss(jdbc);
        Testdaten.leereGaeste(jdbc);
    }

    // ------------------------------------------------------------- Speichern

    @Test
    void ohneAntwortNurEigeneAnlaesse() {
        assertThat(rueckmeldungen.eigene()).isEqualTo(new RueckmeldungStand(
                List.of(Anlass.APERO, Anlass.HOCHZEIT), Map.of(), null, null, null));
        assertThat(rueckmeldungen.eigene().beantwortet()).isFalse();
    }

    @Test
    void speichernUndAendernErsetztDieGanzeAntwort(CapturedOutput ausgabe) {
        speichere(ZU_UND_AB, 2, "  Nüsse \uD83E\uDD5C\r\nund\0 Käse  ", null);
        pruefe(ZU_UND_AB, 2, "Nüsse \uD83E\uDD5C\nund Käse", 0);
        assertThat(zeilen("rueckmeldung", "konto_id = " + kontoId + " AND geaendert_am IS NOT NULL")).isOne();
        assertThat(jdbc.queryForList("SELECT anlass FROM rueckmeldung_antwort", String.class))
                .containsExactlyInAnyOrder("APERO", "HOCHZEIT");

        speichere(Map.of(Anlass.APERO, false, Anlass.HOCHZEIT, true), 10, " ", 0L);
        pruefe(Map.of(Anlass.APERO, false, Anlass.HOCHZEIT, true), 10, null, 1);
        speichere(ZU_UND_AB, 10, null, 1L);
        pruefe(ZU_UND_AB, 10, null, 2);
        assertThat(zeilen("rueckmeldung", "1 = 1")).isOne();
        assertThat(ausgabe.getAll()).doesNotContain("Nüsse", "Käse", "anna@x.ch", "Muster");
    }

    /** Nur die Zusage eines Anlasses aendert sich: Auch das erhoeht die Version. */
    @Test
    void geaenderteZusageErhoehtDieVersion() {
        speichere(Map.of(Anlass.APERO, true, Anlass.HOCHZEIT, true), 2, null, null);
        speichere(ZU_UND_AB, 2, null, 0L);
        pruefe(ZU_UND_AB, 2, null, 1);
    }

    @Test
    void allesAbgesagtSpeichertKeinePersonenzahl() {
        speichere(ALLES_AB, 4, "Schade", null);
        pruefe(ALLES_AB, null, "Schade", 0);
        speichere(ZU_UND_AB, 3, "Schade", 0L);
        speichere(ALLES_AB, 99, "Schade", 1L);
        pruefe(ALLES_AB, null, "Schade", 2);
    }

    @Test
    void ungueltigesWirdNichtGespeichert() {
        pruefeUngueltig(Map.of(Anlass.APERO, true), 2, "", false, false, Anlass.HOCHZEIT);
        pruefeUngueltig(Map.of(), null, "", false, false, Anlass.APERO, Anlass.HOCHZEIT);
        for (Integer personen : Arrays.asList(null, 0, -1, 11)) {
            pruefeUngueltig(ZU_UND_AB, personen, "", true, false);
        }
        pruefeUngueltig(ZU_UND_AB, 1, "x".repeat(501), false, true);
        pruefeUngueltig(Map.of(Anlass.APERO, true), 11, "x".repeat(501), true, true, Anlass.HOCHZEIT);
        assertThat(zeilen("rueckmeldung", "1 = 1")).isZero();

        // Zeilenende zaehlt wie im Browser als ein Zeichen.
        speichere(ZU_UND_AB, 1, "x".repeat(498) + "\r\n" + "y", null);
        assertThat(rueckmeldungen.eigene().bemerkung()).hasSize(500);
    }

    private void pruefeUngueltig(Map<Anlass, Boolean> antworten, Integer personen, String bemerkung,
            boolean personenUngueltig, boolean zuLang, Anlass... offen) {
        RueckmeldungUngueltigException fehler = catchThrowableOfType(RueckmeldungUngueltigException.class,
                () -> speichere(antworten, personen, bemerkung, null));
        assertThat(fehler).isNotNull();
        assertThat(fehler.offeneAnlaesse()).containsExactly(offen);
        assertThat(fehler.personenUngueltig()).isEqualTo(personenUngueltig);
        assertThat(fehler.bemerkungZuLang()).isEqualTo(zuLang);
    }

    // -------------------------------------------------------- Rollen und Konten

    @Test
    void fremderAnlassWirdNichtGespeichert() {
        speichere(Map.of(Anlass.APERO, false, Anlass.HOCHZEIT, false, Anlass.FERIEN, true), 2, null, null);
        pruefe(ALLES_AB, null, null, 0);
        assertThat(zeilen("rueckmeldung_antwort", "anlass = 'FERIEN'")).isZero();
    }

    @Test
    void neueUndEntzogeneRolle() {
        speichere(ZU_UND_AB, 2, null, null);

        anmelden(kontoId, Rolle.APERO, Rolle.HOCHZEIT, Rolle.FERIEN);
        assertThat(rueckmeldungen.eigene().anlaesse()).containsExactly(Anlass.values());
        assertThat(rueckmeldungen.eigene().antworten()).isEqualTo(ZU_UND_AB);
        assertThatThrownBy(() -> speichere(ZU_UND_AB, 2, null, 0L)).isInstanceOf(RueckmeldungUngueltigException.class);

        anmelden(kontoId, Rolle.APERO);
        assertThat(rueckmeldungen.eigene().antworten()).isEqualTo(Map.of(Anlass.APERO, true));
        assertThat(rueckmeldungen.eigene().personen()).isEqualTo(2);
        anmelden(kontoId, Rolle.HOCHZEIT);
        assertThat(rueckmeldungen.eigene().antworten()).isEqualTo(Map.of(Anlass.HOCHZEIT, false));
        assertThat(rueckmeldungen.eigene().personen()).as("keine eigene Zusage mehr").isNull();

        anmelden(kontoId, Rolle.APERO);
        speichere(Map.of(Anlass.APERO, true), 2, null, 0L);
        assertThat(zeilen("rueckmeldung_antwort", "1 = 1")).as("ganze Antwort ersetzt").isOne();
    }

    @Test
    void jedesKontoHatSeineEigeneAntwort() {
        speichere(ZU_UND_AB, 2, "Anna", null);

        anmelden(kontoVon(neuerGast("beat@x.ch")), Rolle.APERO, Rolle.HOCHZEIT);
        assertThat(rueckmeldungen.eigene().version()).isNull();
        speichere(ALLES_AB, null, "Beat", null);

        // Der Admin ohne Haushalt antwortet zu allen Anlaessen, an seinem Konto.
        long admin = jdbc.queryForObject("SELECT id FROM konto WHERE email = ?", Long.class, Testdaten.ADMIN_EMAIL);
        anmelden(admin, Rolle.ADMINISTRATOR);
        assertThat(rueckmeldungen.eigene().anlaesse()).containsExactly(Anlass.values());
        speichere(Map.of(Anlass.APERO, true, Anlass.HOCHZEIT, true, Anlass.FERIEN, true), 1, null, null);

        anmelden(kontoId, Rolle.APERO, Rolle.HOCHZEIT);
        pruefe(ZU_UND_AB, 2, "Anna", 0);
        assertThat(zeilen("rueckmeldung", "1 = 1")).isEqualTo(3);
    }

    @Test
    void ohneAnlassRolleOderKontoAbgelehnt() {
        anmelden(kontoId, Rolle.WUNSCHLISTE);
        assertThatThrownBy(() -> rueckmeldungen.eigene()).isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> speichere(ZU_UND_AB, 2, null, null)).isInstanceOf(AccessDeniedException.class);

        SecurityContextHolder.getContext().setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                "ohne-konto", null, AuthorityUtils.createAuthorityList("ROLE_APERO")));
        assertThat(rueckmeldungen.eigene().version()).isNull();
        assertThatThrownBy(() -> speichere(Map.of(Anlass.APERO, true), 2, null, null))
                .isInstanceOf(AccessDeniedException.class);
        assertThat(zeilen("rueckmeldung", "1 = 1")).isZero();
    }

    // --------------------------------------------------------- Anmeldeschluss

    /** Offen bis 23:59:59 in Zuerich (Sommerzeit), ab Mitternacht gesperrt, mit neuem Datum wieder offen. */
    @Test
    void nachDemAnmeldeschlussGesperrtBisErVerschobenWird(CapturedOutput ausgabe) {
        setzeAnmeldeschluss(LocalDate.of(2027, 5, 31));
        uhr.stelle(Instant.parse("2027-05-31T21:59:59Z"));
        speichere(ZU_UND_AB, 2, "Nüsse", null);

        uhr.stelle(Instant.parse("2027-05-31T22:00:00Z"));
        pruefeGeschlossen(ALLES_AB, null, "Geheim", 0L);
        pruefeGeschlossen(ZU_UND_AB, 2, "Nüsse", 0L);
        pruefe(ZU_UND_AB, 2, "Nüsse", 0);
        assertThat(ausgabe.getAll()).doesNotContain("Nüsse", "Geheim");

        setzeAnmeldeschluss(LocalDate.of(2027, 6, 1));
        speichere(ALLES_AB, null, "Schade", 0L);
        pruefe(ALLES_AB, null, "Schade", 1);
    }

    /** Die Frist zaehlt vor ungueltigen Eingaben und vor dem Konflikt, auch fuer den Admin. */
    @Test
    void gesperrtVorJederAnderenPruefung() {
        speichere(ZU_UND_AB, 2, null, null);
        setzeAnmeldeschluss(LocalDate.of(2026, 12, 24));
        pruefeGeschlossen(Map.of(), 11, "x".repeat(501), 0L);
        pruefeGeschlossen(ALLES_AB, null, null, 7L);
        pruefe(ZU_UND_AB, 2, null, 0);

        long admin = jdbc.queryForObject("SELECT id FROM konto WHERE email = ?", Long.class, Testdaten.ADMIN_EMAIL);
        anmelden(admin, Rolle.ADMINISTRATOR);
        pruefeGeschlossen(Map.of(Anlass.APERO, true, Anlass.HOCHZEIT, true, Anlass.FERIEN, true), 1, null, null);
        assertThat(zeilen("rueckmeldung", "1 = 1")).isOne();

        anmelden(kontoId, Rolle.WUNSCHLISTE);
        assertThatThrownBy(() -> speichere(ZU_UND_AB, 2, null, null)).isInstanceOf(AccessDeniedException.class);
    }

    private void pruefeGeschlossen(Map<Anlass, Boolean> antworten, Integer personen, String bemerkung, Long version) {
        assertThatThrownBy(() -> speichere(antworten, personen, bemerkung, version))
                .isInstanceOf(RueckmeldungGeschlossenException.class);
    }

    private void setzeAnmeldeschluss(LocalDate tag) {
        alsAdmin(() -> anmeldeschluss.setzen(tag, anmeldeschluss.stand().version(), true));
    }

    // -------------------------------------------------------------- Konflikte

    @Test
    void veralteteVersionUeberschreibtNichts() {
        speichere(ZU_UND_AB, 2, null, null);
        assertThatThrownBy(() -> speichere(ALLES_AB, null, null, null))
                .as("zweite Erstantwort").isInstanceOf(RueckmeldungKonfliktException.class);
        speichere(ZU_UND_AB, 3, null, 0L);
        assertThatThrownBy(() -> speichere(ALLES_AB, null, null, 0L))
                .isInstanceOf(RueckmeldungKonfliktException.class);
        pruefe(ZU_UND_AB, 3, null, 1);

        jdbc.update("DELETE FROM rueckmeldung_antwort");
        jdbc.update("DELETE FROM rueckmeldung");
        assertThatThrownBy(() -> speichere(ALLES_AB, null, null, 1L))
                .as("inzwischen geloescht").isInstanceOf(RueckmeldungKonfliktException.class);
    }

    @Test
    void doppeltGesendetSchreibtNichts() {
        speichere(ZU_UND_AB, 2, "Text", null);
        speichere(ZU_UND_AB, 2, "Text ", null);
        speichere(ZU_UND_AB, 2, "Text", 0L);
        pruefe(ZU_UND_AB, 2, "Text", 0);
    }

    /** Beide senden die erste Antwort; die andere Transaktion ist noch offen, der Konflikt faellt erst beim Schreiben auf. */
    @Test
    void gleichzeitigeErstantwort() throws Exception {
        Throwable anders = waehrendOffenerTransaktion(() -> erstantwortDaneben(5), ZU_UND_AB, 2, null);
        assertThat(anders).isInstanceOf(RueckmeldungKonfliktException.class);
        pruefe(ZU_UND_AB, 5, null, 0);

        jdbc.update("DELETE FROM rueckmeldung_antwort");
        jdbc.update("DELETE FROM rueckmeldung");
        Throwable gleich = waehrendOffenerTransaktion(() -> erstantwortDaneben(2), ZU_UND_AB, 2, null);
        assertThat(gleich).as("Doppelklick").isNull();
        pruefe(ZU_UND_AB, 2, null, 0);
    }

    @Test
    void gleichzeitigeAenderung() throws Exception {
        speichere(ZU_UND_AB, 2, null, null);
        Throwable anders = waehrendOffenerTransaktion(
                () -> jdbc.update("UPDATE rueckmeldung SET personen = 7, version = version + 1"), ZU_UND_AB, 3, 0L);
        assertThat(anders).isInstanceOf(RueckmeldungKonfliktException.class);
        pruefe(ZU_UND_AB, 7, null, 1);

        Throwable gleich = waehrendOffenerTransaktion(
                () -> jdbc.update("UPDATE rueckmeldung SET personen = 8, version = version + 1"), ZU_UND_AB, 8, 1L);
        assertThat(gleich).as("Doppelklick").isNull();
        pruefe(ZU_UND_AB, 8, null, 2);
    }

    private void erstantwortDaneben(int personen) {
        jdbc.update("INSERT INTO rueckmeldung (id, konto_id, personen, geaendert_am, version)"
                + " VALUES (-1, ?, ?, '2026-12-25 10:00:00', 0)", kontoId, personen);
        jdbc.update("INSERT INTO rueckmeldung_antwort (rueckmeldung_id, anlass, zusage) VALUES (-1, 'APERO', TRUE)");
        jdbc.update("INSERT INTO rueckmeldung_antwort (rueckmeldung_id, anlass, zusage) VALUES (-1, 'HOCHZEIT', FALSE)");
    }

    /**
     * Speichert in einem zweiten Thread, waehrend {@code daneben} geschrieben, aber noch nicht bestaetigt ist: Er
     * liest den alten Stand und wartet beim Schreiben auf die Zeile.
     *
     * @return Ausnahme beim Speichern, {@code null} bei Erfolg
     */
    private Throwable waehrendOffenerTransaktion(Runnable daneben, Map<Anlass, Boolean> antworten, Integer personen,
            Long version) throws Exception {
        CompletableFuture<Throwable> ergebnis = new CompletableFuture<>();
        new TransactionTemplate(transaktionen).executeWithoutResult(status -> {
            daneben.run();
            Thread.ofPlatform().start(() -> {
                anmelden(kontoId, Rolle.APERO, Rolle.HOCHZEIT);
                try {
                    speichere(antworten, personen, null, version);
                    ergebnis.complete(null);
                } catch (Throwable e) {
                    ergebnis.complete(e);
                }
            });
            assertThatThrownBy(() -> ergebnis.get(1500, TimeUnit.MILLISECONDS)).as("wartet auf die Zeile")
                    .isInstanceOf(TimeoutException.class);
        });
        return ergebnis.get(20, TimeUnit.SECONDS);
    }

    // ---------------------------------------------------------------- Loeschen

    @Test
    void loeschenDesHaushaltsEntferntNurDessenRueckmeldung() {
        speichere(ZU_UND_AB, 2, null, null);
        long beat = kontoVon(neuerGast("beat@x.ch"));
        anmelden(beat, Rolle.APERO, Rolle.HOCHZEIT);
        speichere(ALLES_AB, null, null, null);

        alsAdmin(() -> gaeste.loeschen(haushaltId));

        assertThat(jdbc.queryForList("SELECT konto_id FROM rueckmeldung", Long.class)).containsExactly(beat);
        assertThat(zeilen("rueckmeldung_antwort", "1 = 1")).isEqualTo(2);
        assertThat(zeilen("konto", "id = " + kontoId)).isZero();
    }

    @Test
    void fehlerBeimLoeschenLaesstDieRueckmeldungBestehen() {
        speichere(ZU_UND_AB, 2, "bleibt", null);

        assertThatThrownBy(() -> new TransactionTemplate(transaktionen).executeWithoutResult(status -> {
            alsAdmin(() -> gaeste.loeschen(haushaltId));
            assertThat(zeilen("rueckmeldung", "1 = 1")).as("in der Transaktion schon weg").isZero();
            throw new IllegalStateException("danach schiefgegangen");
        })).hasMessage("danach schiefgegangen");

        anmelden(kontoId, Rolle.APERO, Rolle.HOCHZEIT);
        pruefe(ZU_UND_AB, 2, "bleibt", 0);
    }

    @Test
    void loeschenNurInDerTransaktionDesKontos() {
        assertThatThrownBy(() -> ereignisse.publishEvent(new KontoWirdGeloescht(kontoId)))
                .isInstanceOf(IllegalTransactionStateException.class);
    }

    // ----------------------------------------------------------------- Hilfen

    private void speichere(Map<Anlass, Boolean> antworten, Integer personen, String bemerkung, Long version) {
        rueckmeldungen.speichern(new RueckmeldungEingabe(antworten, personen, bemerkung, version));
    }

    private void pruefe(Map<Anlass, Boolean> antworten, Integer personen, String bemerkung, long version) {
        RueckmeldungStand stand = rueckmeldungen.eigene();
        assertThat(stand.antworten()).isEqualTo(antworten);
        assertThat(stand.personen()).isEqualTo(personen);
        assertThat(stand.bemerkung()).isEqualTo(bemerkung);
        assertThat(stand.version()).isEqualTo(version);
        assertThat(stand.beantwortet()).isTrue();
    }

    private long neuerGast(String email) {
        long[] id = new long[1];
        alsAdmin(() -> id[0] = gaeste.erfassen(new GastDaten("Muster", "Anna", email,
                Set.of(Rolle.APERO, Rolle.HOCHZEIT), Sprache.DE)).id());
        return id[0];
    }

    private long kontoVon(long haushalt) {
        return jdbc.queryForObject("SELECT konto_id FROM haushalt WHERE id = ?", Long.class, haushalt);
    }

    private int zeilen(String tabelle, String bedingung) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM " + tabelle + " WHERE " + bedingung, Integer.class);
    }

    private static void alsAdmin(Runnable aktion) {
        var vorher = SecurityContextHolder.getContext().getAuthentication();
        SecurityContextHolder.getContext().setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                Testdaten.ADMIN_EMAIL, null, AuthorityUtils.createAuthorityList("ROLE_ADMINISTRATOR")));
        try {
            aktion.run();
        } finally {
            SecurityContextHolder.getContext().setAuthentication(vorher);
        }
    }

    private static void anmelden(long konto, Rolle... rollen) {
        var rechte = AuthorityUtils.createAuthorityList(
                Arrays.stream(rollen).map(r -> "ROLE_" + r.name()).toArray(String[]::new));
        SecurityContextHolder.getContext().setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                new KontoBenutzer(konto, "konto-" + konto + "@x.ch", "x", rechte, Sprache.DE), null, rechte));
    }
}
