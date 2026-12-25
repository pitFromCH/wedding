package ch.janaclaudio.hochzeit.zugang;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;

import ch.janaclaudio.hochzeit.common.Rolle;
import ch.janaclaudio.hochzeit.common.Sprache;
import ch.janaclaudio.hochzeit.testbasis.Mailpit;
import ch.janaclaudio.hochzeit.testbasis.Testdaten;
import ch.janaclaudio.hochzeit.testbasis.UhrKontext.StellbareUhr;
import ch.janaclaudio.hochzeit.versand.service.Ausgang;
import ch.janaclaudio.hochzeit.versand.service.Versand;
import ch.janaclaudio.hochzeit.zugang.repository.Konto;
import ch.janaclaudio.hochzeit.zugang.repository.KontoRepository;
import ch.janaclaudio.hochzeit.zugang.service.PasswortVergessen;
import jakarta.mail.internet.MimeMessage;
import java.time.Duration;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * „Passwort vergessen“ (Story 3.5) gegen eine echte Datenbank und Mailpit: wer berechtigt ist, Zeitfenster,
 * parallele Anfragen, Fehlschlag und Sperre vor dem Versand. Laeuft ueber
 * {@link PasswortVergessenMariaDbIT} und {@link PasswortVergessenPostgresIT}; der Scheduler laeuft hier
 * nur von Hand (Intervall 1 h).
 */
@ExtendWith(OutputCaptureExtension.class)
abstract class PasswortVergessenIT {

    private static final String EMAIL = "anna@x.ch";
    /** Bewusst nicht die Vorgabe (15 Minuten), damit die Einstellung geprueft ist. */
    private static final Duration FENSTER = Duration.ofMinutes(20);
    static final String FENSTER_PROPERTY = "app.versand.passwort-vergessen-fenster=PT20M";

    @Autowired
    private PasswortVergessen passwortVergessen;

    @Autowired
    private Versand versand;

    @Autowired
    private KontoRepository konten;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private Mailpit mailpit;

    @Autowired
    private StellbareUhr uhr;

    @Autowired
    private PlatformTransactionManager transaktionen;

    @MockitoSpyBean
    private JavaMailSender smtp;

    @BeforeEach
    void leer() {
        Testdaten.leereGaeste(jdbc);
        mailpit.leeren();
    }

    @Test
    void kontoMitPasswortBekommtEinenEinzelAuftragUndDieMailErstVomScheduler(CapturedOutput ausgabe) {
        long konto = konto(EMAIL, "{noop}alt");

        passwortVergessen.anfordern("  Anna@X.CH ");

        assertThat(jdbc.queryForMap("SELECT typ, prioritaet, status, konto_id, empfaenger, anrede FROM mail_auftrag"))
                .containsEntry("typ", "PASSWORT_VERGESSEN")
                .containsEntry("prioritaet", "EINZEL")
                .containsEntry("status", "OFFEN")
                .containsEntry("konto_id", konto)
                .containsEntry("empfaenger", null)
                .containsEntry("anrede", null);
        assertThat(anzahl("magic_link")).isZero();
        assertThat(mailpit.nachrichten()).isEmpty();

        assertThat(versand.sendeOffene()).isEqualTo(1);

        assertThat(staende()).containsExactly("GESENDET");
        assertThat(anzahl("magic_link")).isEqualTo(1);
        assertThat(mailpit.warteAuf(1)).hasSize(1);
        assertThat(jdbc.queryForObject("SELECT passwort_hash FROM konto WHERE id = ?", String.class, konto))
                .as("altes Passwort gilt bis zum Einloesen").isEqualTo("{noop}alt");
        assertThat(ausgabe.getAll()).contains("Passwort vergessen, Konto " + konto).doesNotContainIgnoringCase(EMAIL);
    }

    @Test
    void unbekannteGesperrteUndNieEingeladeneBekommenNichts() {
        konto("neu@x.ch", null);
        long gesperrt = konto("gesperrt@x.ch", "{noop}alt");
        jdbc.update("UPDATE konto SET gesperrt = ? WHERE id = ?", true, gesperrt);

        for (String email : new String[] {"niemand@x.ch", "neu@x.ch", "gesperrt@x.ch"}) {
            passwortVergessen.anfordern(email);
        }

        assertThat(anzahl("mail_auftrag")).isZero();
    }

    @Test
    void kontoOhnePasswortMitAbgelaufenemLinkBekommtEinenNeuen() {
        long konto = konto(EMAIL, null);
        assertThat(versand.sendeLinkSofort(konto, "Anna")).isEqualTo(Ausgang.GESENDET);
        uhr.vor(Duration.ofDays(15));

        passwortVergessen.anfordern(EMAIL);

        assertThat(versand.sendeOffene()).isEqualTo(1);
        assertThat(gueltigeLinks(konto)).isEqualTo(1);
        assertThat(anzahl("magic_link")).isEqualTo(2);
    }

    @Test
    void hoechstensEineMailProZeitfenster() {
        long konto = konto(EMAIL, "{noop}alt");
        passwortVergessen.anfordern(EMAIL);
        passwortVergessen.anfordern(EMAIL);
        assertThat(anzahl("mail_auftrag")).as("noch offen").isEqualTo(1);
        versand.sendeOffene();
        String ersterLink = jdbc.queryForObject("SELECT token_hash FROM magic_link", String.class);

        uhr.vor(FENSTER.minusSeconds(5));
        passwortVergessen.anfordern(EMAIL);
        assertThat(anzahl("mail_auftrag")).as("im Zeitfenster").isEqualTo(1);

        uhr.vor(Duration.ofSeconds(5));
        passwortVergessen.anfordern(EMAIL);
        assertThat(anzahl("mail_auftrag")).as("nach dem Zeitfenster").isEqualTo(2);
        assertThat(versand.sendeOffene()).isEqualTo(1);
        assertThat(gueltigeLinks(konto)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM magic_link WHERE ungueltig = ? AND token_hash = ?",
                Long.class, true, ersterLink)).isEqualTo(1);
    }

    @Test
    void zeitfensterZaehltAbDemVersand() {
        konto(EMAIL, "{noop}alt");
        passwortVergessen.anfordern(EMAIL);
        uhr.vor(FENSTER.plusMinutes(1));
        assertThat(versand.sendeOffene()).isEqualTo(1);

        passwortVergessen.anfordern(EMAIL);
        assertThat(anzahl("mail_auftrag")).as("eben erst gesendet").isEqualTo(1);

        uhr.vor(FENSTER);
        passwortVergessen.anfordern(EMAIL);
        assertThat(anzahl("mail_auftrag")).as("ein Zeitfenster nach dem Versand").isEqualTo(2);
    }

    @Test
    void alterAuftragInVersandVerhindertEinenZweiten() {
        konto(EMAIL, "{noop}alt");
        passwortVergessen.anfordern(EMAIL);
        jdbc.update("UPDATE mail_auftrag SET status = 'IN_VERSAND'");
        uhr.vor(FENSTER.multipliedBy(2));

        passwortVergessen.anfordern(EMAIL);

        assertThat(staende()).containsExactly("IN_VERSAND");
    }

    @Test
    void kontoOhnePasswortMitNurUngueltigenLinksBekommtEinenAuftrag() {
        long konto = konto(EMAIL, null);
        assertThat(versand.sendeLinkSofort(konto, "Anna")).isEqualTo(Ausgang.GESENDET);
        jdbc.update("UPDATE magic_link SET ungueltig = ?", true);

        passwortVergessen.anfordern(EMAIL);

        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM mail_auftrag WHERE typ = 'PASSWORT_VERGESSEN'",
                Long.class)).isEqualTo(1);
    }

    /** Der Versand haelt die Konto-Zeile waehrend SMTP; eine Anforderung darf nicht darauf warten. */
    @Test
    void gesperrteKontoZeileHaeltDieAnforderungNichtAuf() {
        long konto = konto(EMAIL, "{noop}alt");

        new TransactionTemplate(transaktionen).executeWithoutResult(status -> {
            assertThat(konten.findeMitSperre(konto)).isPresent();
            assertThat(CompletableFuture.runAsync(() -> passwortVergessen.anfordern(EMAIL)))
                    .succeedsWithin(Duration.ofSeconds(5));
        });

        assertThat(staende()).containsExactly("OFFEN");
    }

    @Test
    void langeOffenerAuftragVerhindertEinenZweiten() {
        konto(EMAIL, "{noop}alt");
        passwortVergessen.anfordern(EMAIL);
        uhr.vor(FENSTER.multipliedBy(2));

        passwortVergessen.anfordern(EMAIL);

        assertThat(anzahl("mail_auftrag")).isEqualTo(1);
    }

    @Test
    void vomAdminAnGastMitPasswortGesendeterLinkZaehltFuerDasZeitfenster() {
        long konto = konto(EMAIL, "{noop}alt");
        assertThat(versand.sendePasswortLinkSofort(konto)).isEqualTo(Ausgang.GESENDET);

        passwortVergessen.anfordern(EMAIL);

        assertThat(staende()).containsExactly("GESENDET");
        // Umgekehrt gilt fuer den Administrator kein Zeitfenster.
        assertThat(versand.sendePasswortLinkSofort(konto)).isEqualTo(Ausgang.GESENDET);
        assertThat(gueltigeLinks(konto)).isEqualTo(1);
    }

    @Test
    void vomAdminAnGastOhnePasswortGesendeterLinkZaehltNichtFuerDasZeitfenster() {
        long konto = konto(EMAIL, null);
        versand.sendeLinkSofort(konto, "Anna");

        passwortVergessen.anfordern(EMAIL);

        assertThat(versand.sendeOffene()).isEqualTo(1);
    }

    @Test
    void nachFehlgeschlagenerMailSofortEinNeuerAuftrag() {
        long konto = konto(EMAIL, "{noop}alt");
        doThrow(new MailSendException("nein")).doCallRealMethod().when(smtp).send(any(MimeMessage.class));
        passwortVergessen.anfordern(EMAIL);
        versand.sendeOffene();
        assertThat(staende()).containsExactly("FEHLGESCHLAGEN");
        assertThat(gueltigeLinks(konto)).isZero();

        passwortVergessen.anfordern(EMAIL);
        versand.sendeOffene();

        assertThat(staende()).containsExactly("FEHLGESCHLAGEN", "GESENDET");
    }

    @Test
    void sperreVorDemVersandVerhindertDieMailUndLaesstAlteLinksUnveraendert() {
        long konto = konto(EMAIL, null);
        versand.sendeLinkSofort(konto, "Anna");
        mailpit.warteAuf(1);
        mailpit.leeren();
        List<Map<String, Object>> vorher = jdbc.queryForList("SELECT * FROM magic_link");
        passwortVergessen.anfordern(EMAIL);
        jdbc.update("UPDATE konto SET gesperrt = ? WHERE id = ?", true, konto);

        versand.sendeOffene();

        assertThat(jdbc.queryForMap("SELECT status, fehler FROM mail_auftrag WHERE typ = 'PASSWORT_VERGESSEN'"))
                .containsEntry("status", "FEHLGESCHLAGEN")
                .containsEntry("fehler", "Konto gesperrt");
        assertThat(jdbc.queryForList("SELECT * FROM magic_link")).isEqualTo(vorher);
        assertThat(mailpit.nachrichten()).isEmpty();
    }

    /** Mehr Anfragen als Verbindungen im Pool (10): ein Auftrag, keine gegenseitige Blockade. */
    @Test
    void paralleleAnfragenErgebenEinenAuftrag() throws Exception {
        konto(EMAIL, "{noop}alt");
        ExecutorService pool = Executors.newFixedThreadPool(30);
        try {
            Callable<Void> anfrage = () -> {
                passwortVergessen.anfordern(EMAIL);
                return null;
            };
            for (Future<Void> f : pool.invokeAll(Collections.nCopies(30, anfrage), 20, TimeUnit.SECONDS)) {
                f.get();
            }
        } finally {
            pool.shutdownNow();
        }
        assertThat(anzahl("mail_auftrag")).isEqualTo(1);
    }

    // ----------------------------------------------------------------- Hilfen

    private long konto(String email, String passwortHash) {
        return konten.save(new Konto(email, passwortHash, Set.of(Rolle.HOCHZEIT), Sprache.DE, uhr.instant()))
                .getId();
    }

    private List<String> staende() {
        return jdbc.queryForList("SELECT status FROM mail_auftrag ORDER BY id", String.class);
    }

    private long gueltigeLinks(long konto) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM magic_link WHERE konto_id = ? AND ungueltig = ?",
                Long.class, konto, false);
    }

    private long anzahl(String tabelle) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM " + tabelle, Long.class);
    }
}
