package ch.janaclaudio.hochzeit.versand;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;

import ch.janaclaudio.hochzeit.common.Rolle;
import ch.janaclaudio.hochzeit.common.Sprache;
import ch.janaclaudio.hochzeit.gaeste.service.EmpfaengerGeaendertException;
import ch.janaclaudio.hochzeit.gaeste.service.GaesteVerwaltung;
import ch.janaclaudio.hochzeit.gaeste.service.GastAnsicht;
import ch.janaclaudio.hochzeit.gaeste.service.GastDaten;
import ch.janaclaudio.hochzeit.gaeste.service.LinkErgebnis;
import ch.janaclaudio.hochzeit.gaeste.service.NachsendenVeraltetException;
import ch.janaclaudio.hochzeit.gaeste.service.SammelAuswahl;
import ch.janaclaudio.hochzeit.gaeste.service.SammelVorschau;
import ch.janaclaudio.hochzeit.gaeste.service.Sammelversand;
import ch.janaclaudio.hochzeit.testbasis.Testdaten;
import ch.janaclaudio.hochzeit.testbasis.UhrKontext.StellbareUhr;
import ch.janaclaudio.hochzeit.versand.service.AbbruchErgebnis;
import ch.janaclaudio.hochzeit.versand.service.Ausgang;
import ch.janaclaudio.hochzeit.versand.service.Empfaenger;
import ch.janaclaudio.hochzeit.versand.service.ErneutErgebnis;
import ch.janaclaudio.hochzeit.versand.service.Fehlergrund;
import ch.janaclaudio.hochzeit.versand.service.Fortschritt;
import ch.janaclaudio.hochzeit.versand.service.Fortschritt.EtappenZustand;
import ch.janaclaudio.hochzeit.versand.service.Fortschritt.Zustand;
import ch.janaclaudio.hochzeit.versand.service.LaufAktivException;
import ch.janaclaudio.hochzeit.versand.service.LinkErzeuger;
import ch.janaclaudio.hochzeit.versand.service.LinkText;
import ch.janaclaudio.hochzeit.versand.service.Massenversand;
import ch.janaclaudio.hochzeit.versand.service.Versand;
import ch.janaclaudio.hochzeit.zugang.service.PasswortVergessen;
import jakarta.mail.Message;
import jakarta.mail.internet.MimeMessage;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.concurrent.DelegatingSecurityContextExecutorService;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

/**
 * Massenlauf (Story 3.6), Abbrechen und erneutes Senden (Story 3.7) und neue Links (Story 3.8) gegen eine echte
 * Datenbank mit stellbarer Uhr: Etappen zu 3, Pause 1 Minute, Tageskontingent 8, Sofortversand wartet hoechstens
 * 2 Sekunden. SMTP ist ersetzt und merkt sich die Empfaenger in der Reihenfolge des Versands. Laeuft ueber
 * {@link MassenversandMariaDbIT} und {@link MassenversandPostgresIT}; der Scheduler laeuft nur von Hand.
 */
@WithMockUser(roles = "ADMINISTRATOR")
abstract class MassenversandIT {

    /** 10:00 in Zuerich, weit weg von Mitternacht. */
    private static final Instant MORGEN = Instant.parse("2027-02-01T09:00:00Z");

    @Autowired
    private Massenversand massenversand;

    @Autowired
    private Versand versand;

    @Autowired
    private Sammelversand sammelversand;

    @Autowired
    private GaesteVerwaltung gaeste;

    @Autowired
    private PasswortVergessen passwortVergessen;

    @Autowired
    private StellbareUhr uhr;

    @Autowired
    private JdbcTemplate jdbc;

    @MockitoSpyBean
    private JavaMailSender smtp;

    @MockitoSpyBean
    private LinkErzeuger links;

    private final List<String> gesendet = Collections.synchronizedList(new ArrayList<>());

    /** Adressen, die der Mailserver gerade ablehnt (neben denen mit {@code kaputt}). */
    private final Set<String> abgelehnt = Collections.synchronizedSet(new HashSet<>());

    /** Laeuft nach jeder gesendeten Mail (z. B. um mitten in einer Etappe etwas auszuloesen). */
    private volatile Runnable nachJederMail = () -> { };

    @BeforeEach
    void leer() {
        Testdaten.leereGaeste(jdbc);
        uhr.stelle(MORGEN);
        doAnswer(aufruf -> {
            MimeMessage mail = aufruf.getArgument(0);
            String adresse = mail.getRecipients(Message.RecipientType.TO)[0].toString();
            if (adresse.startsWith("kaputt") || abgelehnt.contains(adresse)) {
                throw new MailSendException("abgelehnt");
            }
            gesendet.add(adresse);
            nachJederMail.run();
            return null;
        }).when(smtp).send(any(MimeMessage.class));
    }

    // ------------------------------------------------------------- Etappen und Pause

    @Test
    void sendetInEtappenMitPauseBisAlleVerarbeitetSind() {
        gaeste(7);
        starten();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM mail_auftrag WHERE prioritaet = 'MASSE'"
                + " AND status = 'OFFEN' AND empfaenger IS NULL AND sprache IS NULL", Long.class)).isEqualTo(7);
        assertThat(anzahl("magic_link")).as("Token erst beim Versand").isZero();
        pruefe(Zustand.LAEUFT, 0, 1);

        assertThat(versand.sendeOffene()).isEqualTo(3);
        pruefe(Zustand.PAUSE, 3, 1);
        assertThat(stand().restPause()).isEqualTo(Duration.ofMinutes(1));
        assertThat(stand().etappen()).containsExactly(EtappenZustand.ERLEDIGT, EtappenZustand.AUSSTEHEND,
                EtappenZustand.AUSSTEHEND);

        uhr.vor(Duration.ofSeconds(59));
        assertThat(versand.sendeOffene()).isZero();
        assertThat(stand().restPause()).isEqualTo(Duration.ofSeconds(1));

        uhr.vor(Duration.ofSeconds(1));
        assertThat(versand.sendeOffene()).isEqualTo(3);
        pruefe(Zustand.PAUSE, 6, 2);

        uhr.vor(Duration.ofMinutes(1));
        assertThat(versand.sendeOffene()).isEqualTo(1);
        pruefe(Zustand.FERTIG, 7, 3);
        assertThat(stand().etappen()).containsOnly(EtappenZustand.ERLEDIGT);
        assertThat(massenversand.laeuft()).isFalse();
        assertThat(gesendet).as("jeder genau einmal, in der Reihenfolge der Liste")
                .containsExactlyElementsOf(IntStream.rangeClosed(1, 7).mapToObj(i -> "gast" + i + "@x.ch").toList());
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM mail_lauf WHERE beendet_am IS NOT NULL"
                + " AND aktiv IS NULL", Long.class)).isEqualTo(1);
    }

    @Test
    void volleLetzteEtappeEndetOhnePause() {
        gaeste(3);
        starten();
        assertThat(versand.sendeOffene()).isEqualTo(3);
        pruefe(Zustand.FERTIG, 3, 1);
    }

    @Test
    void laufBehaeltSeineEtappengroesse() {
        gaeste(4);
        starten();
        // Wie nach einer Aenderung der Konfiguration: der Lauf wurde mit 2 gestartet, konfiguriert sind 3.
        jdbc.update("UPDATE mail_lauf SET etappengroesse = 2");

        assertThat(versand.sendeOffene()).isEqualTo(2);
        assertThat(stand().etappen()).hasSize(2);
        uhr.vor(Duration.ofMinutes(1));
        assertThat(versand.sendeOffene()).isEqualTo(2);
        pruefe(Zustand.FERTIG, 4, 2);
    }

    /** Eine Etappe darf groesser sein als alles, was frueher in einen Scheduler-Durchgang passte (100). */
    @Test
    void grosseEtappeLaeuftOhneUnterbruch() {
        gaeste(1);
        starten();
        long lauf = stand().laufId();
        jdbc.update("UPDATE mail_lauf SET etappengroesse = 120, anzahl = 121");
        jdbc.update("UPDATE mail_auftrag SET konto_id = 0");
        for (int i = 0; i < 120; i++) {
            jdbc.update("INSERT INTO mail_auftrag (id, typ, lauf_id, prioritaet, status, konto_id, anrede, erstellt_am)"
                    + " VALUES (?, 'MAGIC_LINK', ?, 'MASSE', 'OFFEN', 0, 'x', ?)", 1_000_000 + i, lauf,
                    Timestamp.from(MORGEN));
        }

        assertThat(versand.sendeOffene()).isEqualTo(120);
        assertThat(stand().zustand()).isEqualTo(Zustand.PAUSE);
    }

    // ------------------------------------------------------------------- Kontingent

    @Test
    void kontingentHaeltNurDenMassenlaufAnUndZaehltAlleMails() {
        long einzel = kontoVon(gaeste.erfassen(daten("einzel@x.ch")).id());
        for (int i = 0; i < 5; i++) {
            versand.sendeLinkSofort(einzel, "Eva");
        }
        assertThat(massenversand.sendeTestmail(LinkText.EINLADUNG, "admin@x.ch", Sprache.DE, "Eva"))
                .isEqualTo(Ausgang.GESENDET);
        assertThat(massenversand.plan(2).restAnFolgetagen()).isFalse();
        assertThat(massenversand.plan(3).restAnFolgetagen()).isTrue();
        gaeste(4);
        starten();

        assertThat(versand.sendeOffene()).as("6 von 8 schon verbraucht").isEqualTo(2);
        pruefe(Zustand.KONTINGENT, 2, 1);
        uhr.vor(Duration.ofHours(5));
        assertThat(versand.sendeOffene()).isZero();

        // Einzelne Mails gehen trotzdem hinaus.
        assertThat(versand.sendeLinkSofort(einzel, "Eva")).isEqualTo(Ausgang.GESENDET);
        versand.neuerLinkAuftrag(einzel, "Eva");
        assertThat(versand.sendeOffene()).isEqualTo(1);
        pruefe(Zustand.KONTINGENT, 2, 1);

        // Tageswechsel in Zuerich (Winterzeit: 23:00 UTC), nicht in UTC.
        uhr.stelle(Instant.parse("2027-02-01T22:59:59Z"));
        assertThat(versand.sendeOffene()).isZero();
        uhr.stelle(Instant.parse("2027-02-01T23:00:00Z"));
        pruefe(Zustand.LAEUFT, 2, 1);
        assertThat(versand.sendeOffene()).as("Rest der Etappe").isEqualTo(1);
        uhr.vor(Duration.ofMinutes(1));
        assertThat(versand.sendeOffene()).isEqualTo(1);
        pruefe(Zustand.FERTIG, 4, 2);
    }

    @Test
    void kontingentGenauAmEtappenendeWartetAufDenTageswechselNichtNurAufDiePause() {
        long einzel = kontoVon(gaeste.erfassen(daten("einzel@x.ch")).id());
        for (int i = 0; i < 5; i++) {
            versand.sendeLinkSofort(einzel, "Eva");
        }
        gaeste(4);
        starten();

        assertThat(versand.sendeOffene()).as("8 von 8, Etappe voll").isEqualTo(3);
        pruefe(Zustand.KONTINGENT, 3, 1);

        uhr.vor(Duration.ofMinutes(2));
        assertThat(versand.sendeOffene()).as("Pause vorbei").isZero();
        pruefe(Zustand.KONTINGENT, 3, 1);

        uhr.stelle(Instant.parse("2027-02-01T22:59:59Z"));
        assertThat(versand.sendeOffene()).isZero();
        uhr.stelle(Instant.parse("2027-02-01T23:00:00Z"));
        assertThat(versand.sendeOffene()).isEqualTo(1);
        pruefe(Zustand.FERTIG, 4, 2);
    }

    // ------------------------------------------------------------ EINZEL vor MASSE

    @Test
    void einzelmailGehtMittenInDerEtappeUndInDerPauseAlsNaechsteHinaus() {
        long einzel = kontoVon(gaeste.erfassen(daten("einzel@x.ch")).id());
        jdbc.update("UPDATE konto SET gesperrt = ? WHERE id = ?", true, einzel);
        gaeste(4);
        starten();
        jdbc.update("UPDATE konto SET gesperrt = ? WHERE id = ?", false, einzel);
        nachJederMail = () -> {
            nachJederMail = () -> { };
            versand.neuerLinkAuftrag(einzel, "Eva");
        };

        assertThat(versand.sendeOffene()).as("Einzelmail zaehlt nicht zur Etappe").isEqualTo(4);
        assertThat(gesendet).containsExactly("gast1@x.ch", "einzel@x.ch", "gast2@x.ch", "gast3@x.ch");

        versand.neuerLinkAuftrag(einzel, "Eva");
        assertThat(versand.sendeOffene()).isEqualTo(1);
        assertThat(gesendet).last().isEqualTo("einzel@x.ch");
        pruefe(Zustand.PAUSE, 3, 1);
    }

    // --------------------------------------------------------------------- Neustart

    @Test
    void neustartSetztFortUndDiePauseBleibt() {
        gaeste(5);
        starten();
        // Prozessende waehrend der dritten Mail: sie ging hinaus, der Auftrag haengt in Versand.
        nachJederMail = () -> {
            if (gesendet.size() == 3) {
                throw new Absturz();
            }
        };
        assertThatThrownBy(versand::sendeOffene).isInstanceOf(Absturz.class);
        nachJederMail = () -> { };
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM mail_auftrag WHERE status = 'IN_VERSAND'", Long.class))
                .isEqualTo(1);

        assertThat(versand.raeumeNachNeustartAuf()).isEqualTo(1);
        // 2 gesendet, 1 fehlgeschlagen: Etappe voll, die Pause beginnt, auch wenn sie noch nicht gespeichert war.
        assertThat(versand.sendeOffene()).isZero();
        assertThat(stand().fehlgeschlagen()).isEqualTo(1);
        pruefe(Zustand.PAUSE, 2, 1);

        uhr.vor(Duration.ofSeconds(30));
        assertThat(versand.raeumeNachNeustartAuf()).isZero();
        assertThat(versand.sendeOffene()).as("Pause uebersteht den Neustart").isZero();
        assertThat(stand().restPause()).isEqualTo(Duration.ofSeconds(30));

        uhr.vor(Duration.ofSeconds(30));
        assertThat(versand.sendeOffene()).isEqualTo(2);
        pruefe(Zustand.FERTIG, 4, 2);
        assertThat(gesendet).as("keine Mail doppelt").containsExactly("gast1@x.ch", "gast2@x.ch", "gast3@x.ch",
                "gast4@x.ch", "gast5@x.ch");
    }

    @Test
    void neustartBeimLetztenAuftragBeendetDenLauf() {
        gaeste(1);
        starten();
        jdbc.update("UPDATE mail_auftrag SET status = 'IN_VERSAND'");
        assertThat(versand.sendeOffene()).isZero();
        assertThat(massenversand.laeuft()).as("noch in Versand").isTrue();

        versand.raeumeNachNeustartAuf();
        versand.sendeOffene();

        pruefe(Zustand.FERTIG, 0, 1);
        assertThat(stand().fehlgeschlagen()).isEqualTo(1);
    }

    // ------------------------------------------------------- Empfaenger und Fehler

    @Test
    void inzwischenGesperrtGeloeschtOderMitPasswortBekommtNichtsUndZaehltAlsFehlgeschlagen() {
        List<Long> ids = gaeste(5);
        starten();
        gaeste.sperren(ids.get(0));
        gaeste.loeschen(ids.get(1));
        jdbc.update("UPDATE konto SET passwort_hash = '{noop}x' WHERE id = ?", kontoVon(ids.get(2)));

        assertThat(versand.sendeOffene()).isEqualTo(3);
        uhr.vor(Duration.ofMinutes(1));
        assertThat(versand.sendeOffene()).isEqualTo(2);

        assertThat(gesendet).containsExactly("gast4@x.ch", "gast5@x.ch");
        assertThat(stand().fehlgeschlagen()).isEqualTo(3);
        pruefe(Zustand.FERTIG, 2, 2);
    }

    @Test
    void inzwischenEinzelnEingeladenBekommtKeineZweiteMailUndDerLinkBleibtGueltig() {
        List<Long> ids = gaeste(3);
        starten();
        gaeste.neuenLinkSenden(ids.get(1));

        assertThat(versand.sendeOffene()).isEqualTo(3);

        assertThat(gesendet).containsExactly("gast2@x.ch", "gast1@x.ch", "gast3@x.ch");
        assertThat(stand().fehlgeschlagen()).isEqualTo(1);
        pruefe(Zustand.FERTIG, 2, 1);
        assertThat(jdbc.queryForObject("SELECT fehler FROM mail_auftrag WHERE status = 'FEHLGESCHLAGEN'",
                String.class)).isEqualTo("Schon eingeladen");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM magic_link WHERE konto_id = ?", Long.class,
                kontoVon(ids.get(1)))).isEqualTo(1);
        assertThat(gaeste.finde(ids.get(1)).orElseThrow().einladung()).isEqualTo("LINK_OFFEN");
    }

    @Test
    void smtpFehlerLaesstDenGastUneingeladenUndDerNaechsteLaufNimmtIhnWieder() {
        long kaputt = gaeste.erfassen(daten("kaputt@x.ch")).id();
        gaeste(1);
        starten();
        assertThat(versand.sendeOffene()).isEqualTo(2);

        pruefe(Zustand.FERTIG, 1, 1);
        assertThat(gaeste.finde(kaputt).orElseThrow().einladung()).isEqualTo("NICHT_EINGELADEN");
        assertThat(sammelversand.vorschau(SammelAuswahl.EINLADUNGEN, Optional.empty()).empfaenger()).isEqualTo(1);
        starten();
        assertThat(stand().anzahl()).isEqualTo(1);
    }

    @Test
    void empfaengerSindNurNichtGesperrteOhneEinladung() {
        List<Long> ids = gaeste(4);
        gaeste.neuenLinkSenden(ids.get(0));
        gaeste.sperren(ids.get(1));
        jdbc.update("UPDATE konto SET passwort_hash = '{noop}x' WHERE id = ?", kontoVon(ids.get(2)));

        starten();

        assertThat(jdbc.queryForList("SELECT konto_id FROM mail_auftrag WHERE prioritaet = 'MASSE'", Long.class))
                .containsExactly(kontoVon(ids.get(3)));
    }

    @Test
    void getauschterEmpfaengerIstEineAenderungAuchBeiGleicherAnzahl() {
        List<Long> ids = gaeste(2);
        String stand = sammelversand.vorschau(SammelAuswahl.EINLADUNGEN, Optional.empty()).stand();
        gaeste.loeschen(ids.get(0));
        gaeste.erfassen(daten("neu@x.ch"));

        assertThatThrownBy(() -> sammelversand.starten(SammelAuswahl.EINLADUNGEN, stand))
                .isInstanceOf(EmpfaengerGeaendertException.class);
        assertThatThrownBy(() -> sammelversand.starten(SammelAuswahl.EINLADUNGEN, null))
                .isInstanceOf(EmpfaengerGeaendertException.class);
        assertThat(anzahl("mail_lauf")).isZero();
        assertThat(anzahl("mail_auftrag")).isZero();
    }

    // ------------------------------------------------------------------ nur ein Lauf

    @Test
    void zweiGleichzeitigeKlicksStartenNurEinenLauf() throws Exception {
        gaeste(5);
        String stand = sammelversand.vorschau(SammelAuswahl.EINLADUNGEN, Optional.empty()).stand();

        List<Object> ergebnisse = gleichzeitig(() -> {
            sammelversand.starten(SammelAuswahl.EINLADUNGEN, stand);
            return "gestartet";
        });

        assertThat(ergebnisse).filteredOn("gestartet"::equals).hasSize(1);
        assertThat(ergebnisse).filteredOn(e -> !"gestartet".equals(e)).hasOnlyElementsOfType(LaufAktivException.class);
        assertThat(anzahl("mail_lauf")).isEqualTo(1);
        assertThat(anzahl("mail_auftrag")).isEqualTo(5);
    }

    /** Ohne die Sperre in gaeste: die Datenbank laesst nur einen aktiven Lauf zu. */
    @Test
    void datenbankVerhindertZweitenLaufBeiGleichzeitigenStarts() throws Exception {
        List<Empfaenger> empfaenger = List.of(new Empfaenger(1, "A"), new Empfaenger(2, "B"));
        for (int runde = 0; runde < 5; runde++) {
            Testdaten.leereGaeste(jdbc);
            List<Object> ergebnisse = gleichzeitig(() -> massenversand.starteEinladungen(empfaenger));

            assertThat(ergebnisse).filteredOn(Long.class::isInstance).hasSize(1);
            assertThat(ergebnisse).filteredOn(e -> !(e instanceof Long))
                    .hasOnlyElementsOfType(LaufAktivException.class);
            assertThat(anzahl("mail_lauf")).isEqualTo(1);
            assertThat(anzahl("mail_auftrag")).isEqualTo(2);
        }
    }

    @Test
    void zweiterStartWaehrendDesLaufsNachDemEndeWiederMoeglich() {
        gaeste(4);
        starten();
        versand.sendeOffene();
        gaeste.erfassen(daten("spaeter@x.ch"));

        assertThatThrownBy(this::starten).as("in der Pause").isInstanceOf(LaufAktivException.class);
        uhr.vor(Duration.ofMinutes(1));
        versand.sendeOffene();
        starten();

        assertThat(anzahl("mail_lauf")).isEqualTo(2);
        assertThat(stand().anzahl()).isEqualTo(1);
    }

    @Test
    void ohneEmpfaengerEntstehtNichts() {
        assertThatThrownBy(() -> massenversand.starteEinladungen(List.of()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(anzahl("mail_lauf")).isZero();
        assertThat(massenversand.fortschritt()).isEmpty();
    }

    // --------------------------------------------------------------------- Abbrechen

    @Test
    void abbrechenInDerPauseWirktSofortUndEinNeuerLaufDarfStarten() {
        gaeste(7);
        starten();
        versand.sendeOffene();
        long lauf = stand().laufId();
        assertThat(massenversand.offeneImLauf(lauf)).isEqualTo(4);
        assertThat(stand().offeneEmpfaenger()).as("waehrend des Laufs nicht ermittelt").isZero();

        assertThat(massenversand.abbrechen(lauf)).isEqualTo(AbbruchErgebnis.ABGEBROCHEN);

        pruefe(Zustand.ABGEBROCHEN, 3, 1);
        assertThat(massenversand.laeuft()).isFalse();
        assertThat(stand().etappen()).containsExactly(EtappenZustand.ERLEDIGT, EtappenZustand.ABGEBROCHEN,
                EtappenZustand.ABGEBROCHEN);
        assertThat(stand().offeneEmpfaenger()).isEqualTo(4)
                .isEqualTo(sammelversand.vorschau(SammelAuswahl.EINLADUNGEN, Optional.empty()).empfaenger());
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM mail_auftrag WHERE status = 'ABGEBROCHEN'"
                + " AND anrede IS NULL", Long.class)).isEqualTo(4);

        // Doppelklick, Neustart und die naechste Etappe aendern nichts mehr.
        assertThat(massenversand.abbrechen(lauf)).isEqualTo(AbbruchErgebnis.SCHON_ABGEBROCHEN);
        assertThat(massenversand.offeneImLauf(lauf)).isZero();
        assertThat(versand.raeumeNachNeustartAuf()).isZero();
        uhr.vor(Duration.ofHours(1));
        assertThat(versand.sendeOffene()).isZero();
        pruefe(Zustand.ABGEBROCHEN, 3, 1);

        gaeste.erfassen(daten("neu@x.ch"));
        assertThat(stand().offeneEmpfaenger()).as("auch neu erfasste").isEqualTo(5);
        starten();
        assertThat(massenversand.abbrechen(lauf)).as("alte Bestaetigung").isEqualTo(AbbruchErgebnis.ANDERER_LAUF);
        assertThat(massenversand.offeneImLauf(stand().laufId())).isEqualTo(5);
        versand.sendeOffene();
        uhr.vor(Duration.ofMinutes(1));
        uhr.stelle(uhr.instant().plus(Duration.ofDays(1)));
        versand.sendeOffene();
        pruefe(Zustand.FERTIG, 5, 2);
        assertThat(gesendet).as("niemand doppelt").doesNotHaveDuplicates().hasSize(8);
        gaeste.erfassen(daten("spaeter@x.ch"));
        assertThat(stand().offeneEmpfaenger()).as("Lauf ohne Fehler").isZero();
    }

    @Test
    void abbrechenBeiErreichtemKontingent() {
        long einzel = kontoVon(gaeste.erfassen(daten("einzel@x.ch")).id());
        for (int i = 0; i < 7; i++) {
            versand.sendeLinkSofort(einzel, "Eva");
        }
        gaeste(3);
        starten();
        versand.sendeOffene();
        pruefe(Zustand.KONTINGENT, 1, 1);

        assertThat(massenversand.abbrechen(stand().laufId())).isEqualTo(AbbruchErgebnis.ABGEBROCHEN);

        pruefe(Zustand.ABGEBROCHEN, 1, 1);
    }

    @Test
    void abbrechenZuSpaetAendertNichts() {
        gaeste(2);
        starten();
        versand.sendeOffene();

        assertThat(massenversand.abbrechen(stand().laufId())).isEqualTo(AbbruchErgebnis.SCHON_FERTIG);
        assertThat(massenversand.abbrechen(-1)).isEqualTo(AbbruchErgebnis.SCHON_FERTIG);

        pruefe(Zustand.FERTIG, 2, 1);
    }

    @Test
    void abbrechenLaesstEinzelneMailsStehen() {
        long einzel = kontoVon(gaeste.erfassen(daten("einzel@x.ch")).id());
        starten();
        versand.neuerLinkAuftrag(einzel, "Eva");

        massenversand.abbrechen(stand().laufId());

        assertThat(versand.sendeOffene()).isEqualTo(1);
        assertThat(gesendet).containsExactly("einzel@x.ch");
    }

    /** Der erneut freigegebene Auftrag gehoert zum selben Lauf, ist aber EINZEL. */
    @Test
    void abbrechenLaesstFreigegebeneMailDesselbenLaufsStehen() {
        long id = gaeste.erfassen(daten("kaputt@x.ch")).id();
        gaeste(5);
        starten();
        versand.sendeOffene();
        long lauf = stand().laufId();
        long auftrag = stand().fehler().getFirst().auftragId();
        korrigiere(id, "richtig@x.ch");
        jdbc.update("UPDATE mail_auftrag SET status = 'OFFEN', prioritaet = 'EINZEL', fehler = NULL WHERE id = ?",
                auftrag);

        assertThat(massenversand.abbrechen(lauf)).isEqualTo(AbbruchErgebnis.ABGEBROCHEN);

        assertThat(jdbc.queryForObject("SELECT status FROM mail_auftrag WHERE id = ?", String.class, auftrag))
                .isEqualTo("OFFEN");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM mail_auftrag WHERE lauf_id = ?"
                + " AND status = 'ABGEBROCHEN' AND prioritaet = 'MASSE'", Long.class, lauf)).isEqualTo(3);
        assertThat(versand.sendeOffene()).isEqualTo(1);
        assertThat(gesendet).containsExactly("gast1@x.ch", "gast2@x.ch", "richtig@x.ch");
        pruefe(Zustand.ABGEBROCHEN, 3, 1);
    }

    @Test
    void nichtMehrAbbrechbarWennNurNochDieLetzteMailUnterwegsIst() {
        gaeste(2);
        starten();
        List<Boolean> abbrechbar = new ArrayList<>();
        nachJederMail = () -> abbrechbar.add(stand().abbrechbar());

        versand.sendeOffene();

        assertThat(abbrechbar).containsExactly(true, false);
    }

    /** Eine Mail steckt gerade in SMTP: Abbrechen wartet nicht darauf, sie geht noch hinaus, sonst keine. */
    @Test
    void abbrechenMittenInDerEtappeLaesstNurDieBegonneneMailHinaus() throws Exception {
        gaeste(5);
        starten();
        long lauf = stand().laufId();
        CountDownLatch inSmtp = new CountDownLatch(1);
        CountDownLatch weiter = new CountDownLatch(1);
        nachJederMail = () -> {
            if (gesendet.size() == 2) {
                inSmtp.countDown();
                warte(weiter);
            }
        };
        try (ExecutorService scheduler = Executors.newSingleThreadExecutor()) {
            Future<Integer> durchgang = scheduler.submit(versand::sendeOffene);
            try {
                warte(inSmtp);
                assertThat(massenversand.abbrechen(lauf)).isEqualTo(AbbruchErgebnis.ABGEBROCHEN);
                assertThat(durchgang.isDone()).isFalse();
                assertThat(stand().zustand()).isEqualTo(Zustand.WIRD_ABGEBROCHEN);
                assertThat(stand().laeuft()).isTrue();
                assertThat(stand().abbrechbar()).isFalse();
                assertThatThrownBy(this::starten).isInstanceOf(LaufAktivException.class);
            } finally {
                weiter.countDown();
            }
            assertThat(durchgang.get()).isEqualTo(2);
        }

        pruefe(Zustand.ABGEBROCHEN, 2, 1);
        assertThat(gesendet).containsExactly("gast1@x.ch", "gast2@x.ch");
        assertThat(massenversand.laeuft()).isFalse();
    }

    @Test
    void neustartWaehrendDesAbbruchsBeendetDenLauf() {
        gaeste(3);
        starten();
        jdbc.update("UPDATE mail_auftrag SET status = 'IN_VERSAND' WHERE id = (SELECT * FROM"
                + " (SELECT MIN(id) FROM mail_auftrag) m)");
        massenversand.abbrechen(stand().laufId());
        assertThat(massenversand.laeuft()).isTrue();

        versand.raeumeNachNeustartAuf();
        assertThat(versand.sendeOffene()).isZero();

        pruefe(Zustand.ABGEBROCHEN, 0, 1);
        assertThat(stand().fehler()).extracting(Fortschritt.Fehler::grund).containsExactly(Fehlergrund.NEUSTART);
    }

    @Test
    void abbrechenGegenDenLaufendenSchedulerOhneFehlerUndOhneDoppelteMail() throws Exception {
        for (int runde = 0; runde < 15; runde++) {
            leer();
            gesendet.clear();
            gaeste(5);
            starten();
            long lauf = stand().laufId();
            int ab = runde % 5;
            CountDownLatch los = new CountDownLatch(1);
            nachJederMail = () -> {
                if (gesendet.size() > ab) {
                    los.countDown();
                }
            };
            try (ExecutorService scheduler = Executors.newSingleThreadExecutor()) {
                Future<Integer> durchgang = scheduler.submit(versand::sendeOffene);
                if (ab < 3) {
                    warte(los);
                }
                massenversand.abbrechen(lauf);
                durchgang.get();
            }
            versand.sendeOffene();

            assertThat(massenversand.laeuft()).isFalse();
            assertThat(gesendet).doesNotHaveDuplicates().hasSize(stand().gesendet());
            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM mail_auftrag WHERE status IN"
                    + " ('GESENDET', 'ABGEBROCHEN')", Long.class)).isEqualTo(5);
        }
    }

    // ----------------------------------------------------------------- Erneut senden

    @Test
    void korrigierteAdresseBekommtDieEinladungUndDieZahlenStimmen() {
        long id = gaeste.erfassen(daten("kaputt@x.ch")).id();
        gaeste(1);
        starten();
        versand.sendeOffene();
        // Wie ein Einladungslauf von vor V8: Einladungen brauchen den Stand der Links nicht.
        jdbc.update("UPDATE mail_lauf SET letzter_link = NULL");
        Fortschritt.Fehler fehler = stand().fehler().getFirst();
        assertThat(fehler.gast().email()).isEqualTo("kaputt@x.ch");
        assertThat(fehler.gast().haushaltId()).isEqualTo(id);
        assertThat(fehler.grund()).isEqualTo(Fehlergrund.SONST);
        assertThat(fehler.erneutMoeglich()).isTrue();

        ErneutErgebnis nochmals = massenversand.erneutSenden(fehler.auftragId());
        assertThat(nochmals.gesendet()).isFalse();
        assertThat(nochmals.grund()).isEqualTo(Fehlergrund.SONST);
        assertThat(stand().fehlgeschlagen()).isEqualTo(1);

        korrigiere(id, "richtig@x.ch");
        assertThat(stand().fehler().getFirst().gast().email()).isEqualTo("richtig@x.ch");
        assertThat(massenversand.erneutSenden(fehler.auftragId()).gesendet()).isTrue();

        assertThat(gesendet).containsExactly("gast1@x.ch", "richtig@x.ch");
        assertThat(stand().fehler()).isEmpty();
        assertThat(stand().offeneEmpfaenger()).isZero();
        pruefe(Zustand.FERTIG, 2, 1);
        assertThat(gaeste.finde(id).orElseThrow().einladung()).isEqualTo("LINK_OFFEN");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM mail_auftrag WHERE anrede IS NOT NULL", Long.class))
                .isZero();
        assertThat(massenversand.erneutSenden(fehler.auftragId()).grund()).as("veraltete Seite")
                .isEqualTo(Fehlergrund.SCHON_EINGELADEN);
        assertThat(gesendet).hasSize(2);
    }

    /** Waehrend der Auftrag erneut in Versand ist, darf der Takt die Etappe nicht wieder oeffnen. */
    @Test
    void erneutSendenInDerPauseLaesstPauseUndEtappeUnveraendert() {
        long id = gaeste.erfassen(daten("kaputt@x.ch")).id();
        gaeste(4);
        starten();
        assertThat(versand.sendeOffene()).isEqualTo(3);
        long auftrag = stand().fehler().getFirst().auftragId();
        korrigiere(id, "richtig@x.ch");
        uhr.vor(Duration.ofSeconds(20));
        List<Fortschritt> waehrenddessen = new ArrayList<>();
        nachJederMail = () -> {
            nachJederMail = () -> { };
            waehrenddessen.add(stand());
            assertThat(versand.sendeOffene()).as("Pause gilt weiter").isZero();
        };

        assertThat(massenversand.erneutSenden(auftrag).gesendet()).isTrue();

        assertThat(waehrenddessen).singleElement().satisfies(f -> {
            assertThat(f.verarbeitet()).isEqualTo(3);
            assertThat(f.etappen()).first().isEqualTo(EtappenZustand.ERLEDIGT);
        });
        pruefe(Zustand.PAUSE, 3, 1);
        assertThat(stand().restPause()).isEqualTo(Duration.ofSeconds(40));
        assertThat(versand.sendeOffene()).isZero();
        uhr.vor(Duration.ofSeconds(40));
        assertThat(versand.sendeOffene()).isEqualTo(2);
        pruefe(Zustand.FERTIG, 5, 2);
        assertThat(gesendet).containsExactly("gast1@x.ch", "gast2@x.ch", "richtig@x.ch", "gast3@x.ch", "gast4@x.ch");
    }

    @Test
    void doppelklickAufErneutSendenSendetEineMail() throws Exception {
        long id = gaeste.erfassen(daten("kaputt@x.ch")).id();
        starten();
        versand.sendeOffene();
        long auftrag = stand().fehler().getFirst().auftragId();
        korrigiere(id, "richtig@x.ch");
        nachJederMail = () -> warteKurz();

        List<Object> ergebnisse = gleichzeitig(() -> massenversand.erneutSenden(auftrag));

        assertThat(gesendet).containsExactly("richtig@x.ch");
        assertThat(ergebnisse).allSatisfy(e -> assertThat(e).isInstanceOfSatisfying(ErneutErgebnis.class,
                r -> assertThat(r.gesendet()).isTrue()));
        assertThat(anzahl("magic_link")).isEqualTo(1);
    }

    /** Derselbe Gast steht im alten Lauf als Fehler und im neuen als offen; beide gehen gleichzeitig los. */
    @Test
    void erneutSendenUndNeuerLaufGleichzeitigErgebenEineEinladung() throws Exception {
        for (int runde = 0; runde < 5; runde++) {
            leer();
            gesendet.clear();
            long id = gaeste.erfassen(daten("kaputt@x.ch")).id();
            starten();
            versand.sendeOffene();
            long alt = stand().fehler().getFirst().auftragId();
            korrigiere(id, "richtig@x.ch");
            starten();
            nachJederMail = () -> warteKurz();
            CyclicBarrier los = new CyclicBarrier(2);
            try (ExecutorService scheduler = Executors.newSingleThreadExecutor()) {
                Future<Integer> durchgang = scheduler.submit(() -> {
                    los.await();
                    return versand.sendeOffene();
                });
                los.await();
                massenversand.erneutSenden(alt);
                durchgang.get();
            }

            assertThat(gesendet).containsExactly("richtig@x.ch");
            assertThat(anzahl("magic_link")).isEqualTo(1);
        }
    }

    /** Kommt im Lauf noch dran: sofort gesendet, umginge die Mail Etappe, Pause und Kontingent. */
    @Test
    void erneutSendenEinerNochOffenenMailDesLaufsSendetNichts() {
        gaeste(4);
        starten();
        versand.sendeOffene();
        long offen = jdbc.queryForObject("SELECT id FROM mail_auftrag WHERE status = 'OFFEN'", Long.class);

        assertThat(massenversand.erneutSenden(offen).art()).isEqualTo(ErneutErgebnis.Art.IM_LAUF);
        jdbc.update("UPDATE mail_auftrag SET status = 'IN_VERSAND' WHERE id = ?", offen);
        assertThat(massenversand.erneutSenden(offen).art()).isEqualTo(ErneutErgebnis.Art.IM_LAUF);
        jdbc.update("UPDATE mail_auftrag SET status = 'OFFEN' WHERE id = ?", offen);

        assertThat(gesendet).hasSize(3);
        pruefe(Zustand.PAUSE, 3, 1);
        assertThat(jdbc.queryForObject("SELECT prioritaet FROM mail_auftrag WHERE id = ?", String.class, offen))
                .isEqualTo("MASSE");
        uhr.vor(Duration.ofMinutes(1));
        assertThat(versand.sendeOffene()).isEqualTo(1);
    }

    /** Der Scheduler steckt in SMTP: Wer sofort senden will, wartet begrenzt, und die Mails gehen danach hinaus. */
    @Test
    void sofortversandWartetBegrenztUndMeldetOffenenAusgang() throws Exception {
        long kaputt = gaeste.erfassen(daten("kaputt@x.ch")).id();
        starten();
        versand.sendeOffene();
        long auftrag = stand().fehler().getFirst().auftragId();
        korrigiere(kaputt, "richtig@x.ch");
        long blockiert = kontoVon(gaeste.erfassen(daten("blockiert@x.ch")).id());
        long einzel = gaeste.erfassen(daten("einzel@x.ch")).id();
        versand.neuerLinkAuftrag(blockiert, "Bea");
        CountDownLatch inSmtp = new CountDownLatch(1);
        CountDownLatch weiter = new CountDownLatch(1);
        nachJederMail = () -> {
            inSmtp.countDown();
            warte(weiter);
        };
        try (ExecutorService scheduler = Executors.newSingleThreadExecutor()) {
            Future<Integer> durchgang = scheduler.submit(versand::sendeOffene);
            try {
                warte(inSmtp);
                long start = System.nanoTime();
                assertThat(massenversand.erneutSenden(auftrag).art()).isEqualTo(ErneutErgebnis.Art.NOCH_UNTERWEGS);
                assertThat(Duration.ofNanos(System.nanoTime() - start))
                        .isBetween(Duration.ofSeconds(2), Duration.ofSeconds(4));
                assertThat(gaeste.neuenLinkSenden(einzel).ergebnis()).isEqualTo(LinkErgebnis.NOCH_UNTERWEGS);
                assertThat(massenversand.sendeTestmail(LinkText.EINLADUNG, "admin@x.ch", Sprache.DE, "Eva"))
                        .isEqualTo(Ausgang.OFFEN);
                assertThat(gesendet).containsExactly("blockiert@x.ch");
            } finally {
                weiter.countDown();
            }
            assertThat(durchgang.get()).isEqualTo(4);
        }

        assertThat(gesendet).containsExactlyInAnyOrder("blockiert@x.ch", "richtig@x.ch", "einzel@x.ch", "admin@x.ch");
        pruefe(Zustand.FERTIG, 1, 1);
    }

    @Test
    void veraltetesErneutSendenSendetNichtsUndNenntDenGrund() {
        List<Long> ids = IntStream.rangeClosed(1, 3)
                .mapToObj(i -> gaeste.erfassen(daten("kaputt" + i + "@x.ch")).id()).toList();
        starten();
        versand.sendeOffene();
        List<Long> auftraege = stand().fehler().stream().map(Fortschritt.Fehler::auftragId).toList();
        gaeste.sperren(ids.get(0));
        jdbc.update("UPDATE konto SET passwort_hash = '{noop}x' WHERE id = ?", kontoVon(ids.get(1)));
        gaeste.loeschen(ids.get(2));

        assertThat(auftraege).extracting(a -> massenversand.erneutSenden(a).grund())
                .containsExactly(Fehlergrund.GESPERRT, Fehlergrund.PASSWORT_GESETZT, Fehlergrund.GELOESCHT);

        assertThat(gesendet).isEmpty();
        assertThat(stand().fehler()).hasSize(3).noneMatch(Fortschritt.Fehler::erneutMoeglich);
        assertThat(stand().fehler().get(2).gast()).isNull();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM mail_auftrag WHERE status = 'FEHLGESCHLAGEN'"
                + " AND prioritaet = 'MASSE'", Long.class)).as("Auftraege unveraendert").isEqualTo(3);
    }

    @Test
    void erneutSendenGiltNurFuerAuftraegeEinesLaufs() {
        long id = gaeste.erfassen(daten("kaputt@x.ch")).id();
        gaeste.neuenLinkSenden(id);
        long einzel = jdbc.queryForObject("SELECT id FROM mail_auftrag", Long.class);
        korrigiere(id, "richtig@x.ch");

        assertThat(massenversand.erneutSenden(einzel).gesendet()).isFalse();
        assertThat(massenversand.erneutSenden(-1).gesendet()).isFalse();
        assertThat(gesendet).isEmpty();

        starten();
        assertThat(stand().fehler()).as("einzelne Mails nicht in der Liste").isEmpty();
        massenversand.abbrechen(stand().laufId());
        long abgebrochen = jdbc.queryForObject("SELECT id FROM mail_auftrag WHERE status = 'ABGEBROCHEN'", Long.class);
        assertThat(massenversand.erneutSenden(abgebrochen).gesendet()).isFalse();
        assertThat(gesendet).isEmpty();
    }

    /** Prozessende zwischen „freigegeben“ und Versand: der Scheduler sendet die Mail, der Lauf bleibt beendet. */
    @Test
    void freigegebenerAuftragUeberstehtDenNeustart() {
        long id = gaeste.erfassen(daten("kaputt@x.ch")).id();
        starten();
        versand.sendeOffene();
        korrigiere(id, "richtig@x.ch");
        jdbc.update("UPDATE mail_auftrag SET status = 'OFFEN', prioritaet = 'EINZEL', fehler = NULL");

        assertThat(versand.raeumeNachNeustartAuf()).isZero();
        assertThat(versand.sendeOffene()).isEqualTo(1);

        pruefe(Zustand.FERTIG, 1, 1);
        assertThat(gesendet).containsExactly("richtig@x.ch");
    }

    // ------------------------------------------------------------------ Neue Links

    @Test
    void neueLinksGehenAnOffeneUndAbgelaufeneUndErsetzenDieAlten() {
        List<Long> ids = mitLink(5);
        jdbc.update("UPDATE magic_link SET gueltig_bis = ? WHERE konto_id IN (?, ?)",
                Timestamp.from(MORGEN.minus(Duration.ofDays(1))),
                kontoVon(ids.get(1)), kontoVon(ids.get(3)));
        setzePasswort(ids.get(2));
        gaeste.sperren(ids.get(3));
        gaeste.erfassen(daten("neu@x.ch"));
        assertThat(gaeste.finde(ids.get(1)).orElseThrow().einladung()).isEqualTo("LINK_ABGELAUFEN");

        SammelVorschau vorschau = vorschauNeueLinks();
        assertThat(vorschau.empfaenger()).isEqualTo(3);
        assertThat(vorschau.gesperrt()).isEqualTo(1);
        assertThat(vorschau.frische()).isZero();
        startenNeueLinks();
        assertThat(jdbc.queryForList("SELECT DISTINCT typ FROM mail_auftrag WHERE lauf_id = ?", String.class,
                stand().laufId())).containsExactly("NEUER_LINK");

        assertThat(versand.sendeOffene()).isEqualTo(3);

        assertThat(gesendet).containsExactly("gast1@x.ch", "gast2@x.ch", "gast5@x.ch");
        pruefe(Zustand.FERTIG, 3, 1);
        assertThat(stand().typ()).isEqualTo("NEUE_LINKS");
        assertThat(stand().offeneEmpfaenger()).as("alle erreicht").isZero();
        for (int gast : new int[] {0, 1, 4}) {
            assertThat(gueltigeLinks(ids.get(gast))).isEqualTo(1);
            assertThat(gaeste.finde(ids.get(gast)).orElseThrow().resttage()).isEqualTo(14);
        }
        assertThat(linksVon(ids.get(2))).isEqualTo(1);
        assertThat(linksVon(ids.get(3))).isEqualTo(1);
    }

    /** Die Uhr steht: Alle Links haben denselben Zeitpunkt wie der Start, nur die Reihenfolge entscheidet. */
    @Test
    void linkAusDerselbenSekundeVorDemStartZaehltNichtDanachSchon() {
        List<Long> ids = gaeste(2);
        ids.forEach(gaeste::neuenLinkSenden);
        startenNeueLinks();
        gaeste.neuenLinkSenden(ids.get(1));
        gesendet.clear();

        assertThat(versand.sendeOffene()).isEqualTo(2);

        assertThat(gesendet).as("vorher: bekommt den neuen, danach: keinen zweiten").containsExactly("gast1@x.ch");
        assertThat(stand().fehler()).singleElement().satisfies(f -> {
            assertThat(f.grund()).isEqualTo(Fehlergrund.NEUERER_LINK);
            assertThat(f.gast().email()).isEqualTo("gast2@x.ch");
            assertThat(f.erneutMoeglich()).isFalse();
        });
        assertThat(linksVon(ids.get(1))).isEqualTo(2);
        assertThat(gueltigeLinks(ids.get(1))).as("der einzeln gesendete gilt weiter").isEqualTo(1);
        assertThat(stand().offeneEmpfaenger()).isZero();
    }

    @Test
    void passwortVergessenOderPasswortWaehrendDesLaufsErgibtKeineMailAusDemLauf() {
        List<Long> ids = mitLink(3);
        startenNeueLinks();
        passwortVergessen.anfordern("gast1@x.ch");
        setzePasswort(ids.get(1));

        assertThat(versand.sendeOffene()).as("Passwort vergessen und drei aus dem Lauf").isEqualTo(4);

        assertThat(gesendet).containsExactly("gast1@x.ch", "gast3@x.ch");
        assertThat(stand().fehler()).extracting(Fortschritt.Fehler::grund)
                .containsExactly(Fehlergrund.NEUERER_LINK, Fehlergrund.PASSWORT_GESETZT);
        assertThat(gueltigeLinks(ids.get(0))).isEqualTo(1);
    }

    @Test
    void fehlerLaesstDenAltenLinkGueltigUndErneutSendenSendetGenauEineMail() throws Exception {
        long id = mitLink(1).getFirst();
        String alt = jdbc.queryForObject("SELECT token_hash FROM magic_link", String.class);
        abgelehnt.add("gast1@x.ch");
        startenNeueLinks();
        versand.sendeOffene();

        pruefe(Zustand.FERTIG, 0, 1);
        assertThat(jdbc.queryForList("SELECT token_hash FROM magic_link WHERE ungueltig = ?", String.class, false))
                .containsExactly(alt);
        assertThat(stand().offeneEmpfaenger()).isEqualTo(1);
        long auftrag = stand().fehler().getFirst().auftragId();

        abgelehnt.clear();
        nachJederMail = () -> warteKurz();
        List<Object> ergebnisse = gleichzeitig(() -> massenversand.erneutSenden(auftrag));

        assertThat(gesendet).containsExactly("gast1@x.ch");
        assertThat(ergebnisse).allSatisfy(e -> assertThat(e).isInstanceOfSatisfying(ErneutErgebnis.class, r -> {
            assertThat(r.gesendet()).isTrue();
            assertThat(r.typ()).isEqualTo("NEUE_LINKS");
        }));
        assertThat(gueltigeLinks(id)).isEqualTo(1);
        assertThat(massenversand.erneutSenden(auftrag).grund()).as("veraltete Seite")
                .isEqualTo(Fehlergrund.NEUERER_LINK);
        assertThat(gesendet).hasSize(1);
    }

    /** Prozessende nach der Uebergabe an SMTP: kein zweiter Versuch von selbst, der alte Link gilt weiter. */
    @Test
    void neustartWaehrendNeuerLinksSendetNiemandemDoppelt() {
        List<Long> ids = mitLink(2);
        startenNeueLinks();
        nachJederMail = () -> {
            throw new Absturz();
        };
        assertThatThrownBy(versand::sendeOffene).isInstanceOf(Absturz.class);
        nachJederMail = () -> { };

        versand.raeumeNachNeustartAuf();
        versand.sendeOffene();

        assertThat(gesendet).containsExactly("gast1@x.ch", "gast2@x.ch");
        assertThat(stand().fehler()).extracting(Fortschritt.Fehler::grund).containsExactly(Fehlergrund.NEUSTART);
        assertThat(linksVon(ids.get(0))).isEqualTo(1);
        assertThat(gueltigeLinks(ids.get(0))).isEqualTo(1);
    }

    @Test
    void abbrechenUndNachsendenErreichtJedenGenauEinmal() {
        mitLink(7);
        abgelehnt.add("gast2@x.ch");
        startenNeueLinks();
        versand.sendeOffene();
        long lauf = stand().laufId();
        assertThatThrownBy(() -> sammelversand.vorschau(SammelAuswahl.nachsenden(lauf), Optional.empty()))
                .as("laeuft noch").isInstanceOf(NachsendenVeraltetException.class);
        massenversand.abbrechen(lauf);
        abgelehnt.clear();
        assertThat(stand().offeneEmpfaenger()).as("gast2 und vier abgebrochene").isEqualTo(5);

        // Seither: einer bekam einzeln einen Link, einer setzte sein Passwort, einer ist gesperrt.
        List<Long> ids = jdbc.queryForList("SELECT id FROM haushalt ORDER BY id", Long.class);
        gaeste.neuenLinkSenden(ids.get(3));
        setzePasswort(ids.get(4));
        gaeste.sperren(ids.get(5));
        // Nicht aus diesem Lauf, aber mit offenem Link.
        gaeste.neuenLinkSenden(gaeste.erfassen(daten("spaeter@x.ch")).id());
        assertThat(stand().offeneEmpfaenger()).isEqualTo(2);
        SammelAuswahl nachsenden = SammelAuswahl.nachsenden(lauf);
        SammelVorschau vorschau = sammelversand.vorschau(nachsenden, Optional.empty());
        assertThat(vorschau.empfaenger()).isEqualTo(2);
        assertThat(vorschau.gesperrt()).isEqualTo(1);
        assertThat(vorschauNeueLinks().empfaenger()).as("normale Vorschau: alle").isEqualTo(6);

        sammelversand.starten(nachsenden, vorschau.stand());
        uhr.vor(Duration.ofDays(1));
        versand.sendeOffene();

        pruefe(Zustand.FERTIG, 2, 1);
        assertThat(gesendet).containsExactly("gast1@x.ch", "gast3@x.ch", "gast4@x.ch", "spaeter@x.ch",
                "gast2@x.ch", "gast7@x.ch");
        assertThatThrownBy(() -> sammelversand.starten(nachsenden, vorschau.stand()))
                .isInstanceOf(NachsendenVeraltetException.class);
    }

    @Test
    void nachsendenNurFuerDenNeuestenLaufNeuerLinks() {
        mitLink(1);
        gaeste.erfassen(daten("kaputt@x.ch"));
        starten();
        versand.sendeOffene();
        long einladungslauf = stand().laufId();
        abgelehnt.add("gast1@x.ch");
        startenNeueLinks();
        versand.sendeOffene();
        long neueLinks = stand().laufId();
        assertThat(massenversand.nichtErreicht(neueLinks)).isPresent();

        for (long lauf : new long[] {einladungslauf, -1, neueLinks + 1000}) {
            assertThatThrownBy(() -> sammelversand.vorschau(SammelAuswahl.nachsenden(lauf), Optional.empty()))
                    .isInstanceOf(NachsendenVeraltetException.class);
        }
        starten();
        versand.sendeOffene();
        assertThat(massenversand.nichtErreicht(neueLinks)).as("inzwischen anderer Lauf").isEmpty();
        assertThat(massenversand.nichtErreicht(stand().laufId())).as("Einladungen").isEmpty();
    }

    /** Nach dem Lauf sind dieselben Gaeste wieder Empfaenger; die alte Bestaetigung gilt trotzdem nicht mehr. */
    @Test
    void alteBestaetigungStartetNachDemLaufKeinenZweiten() {
        mitLink(2);
        String stand = vorschauNeueLinks().stand();
        sammelversand.starten(SammelAuswahl.NEUE_LINKS, stand);
        assertThatThrownBy(() -> sammelversand.starten(SammelAuswahl.NEUE_LINKS, stand))
                .isInstanceOf(LaufAktivException.class);
        versand.sendeOffene();

        assertThatThrownBy(() -> sammelversand.starten(SammelAuswahl.NEUE_LINKS, stand))
                .isInstanceOf(EmpfaengerGeaendertException.class);

        assertThat(versand.sendeOffene()).isZero();
        assertThat(gesendet).hasSize(2);
    }

    /** Der Lauf ersetzte sonst den gerade gesendeten Link, von dem die Vorschau nichts wusste. */
    @Test
    void linkZwischenVorschauUndStartVerhindertDenStart() {
        List<Long> ids = mitLink(2);
        String vorEinzelnem = vorschauNeueLinks().stand();
        gaeste.neuenLinkSenden(ids.get(0));
        assertThatThrownBy(() -> sammelversand.starten(SammelAuswahl.NEUE_LINKS, vorEinzelnem))
                .isInstanceOf(EmpfaengerGeaendertException.class);

        String vorPasswortVergessen = vorschauNeueLinks().stand();
        passwortVergessen.anfordern("gast2@x.ch");
        assertThat(versand.sendeOffene()).isEqualTo(1);
        assertThatThrownBy(() -> sammelversand.starten(SammelAuswahl.NEUE_LINKS, vorPasswortVergessen))
                .isInstanceOf(EmpfaengerGeaendertException.class);

        assertThat(anzahl("mail_lauf")).isZero();
        startenNeueLinks();
        assertThat(anzahl("mail_lauf")).as("mit neuer Vorschau").isEqualTo(1);
    }

    /** Der Stand der Links wird vor der Auswahl gelesen: Ein Link genau dazwischen darf nicht unbemerkt bleiben. */
    @Test
    void linkWaehrendDesStartsVerhindertDenStart() {
        List<Long> ids = mitLink(1);
        String stand = vorschauNeueLinks().stand();
        doAnswer(aufruf -> {
            gaeste.neuenLinkSenden(ids.getFirst());
            return aufruf.callRealMethod();
        }).when(links).letzterLink();

        assertThatThrownBy(() -> sammelversand.starten(SammelAuswahl.NEUE_LINKS, stand))
                .isInstanceOf(EmpfaengerGeaendertException.class);

        assertThat(anzahl("mail_lauf")).isZero();
        assertThat(versand.sendeOffene()).isZero();
        assertThat(gesendet).as("nur der einzelne Link").containsExactly("gast1@x.ch");
    }

    @Test
    void hoechstensEinLaufEgalWelcherArt() {
        mitLink(1);
        String stand = vorschauNeueLinks().stand();
        gaeste.erfassen(daten("neu@x.ch"));
        starten();

        assertThat(vorschauNeueLinks().startbar()).isFalse();
        assertThatThrownBy(() -> sammelversand.starten(SammelAuswahl.NEUE_LINKS, stand))
                .isInstanceOf(LaufAktivException.class);
        assertThatThrownBy(() -> massenversand.starteNeueLinks(List.of(new Empfaenger(1, "A")), 0))
                .isInstanceOf(LaufAktivException.class);
        assertThat(anzahl("mail_lauf")).isEqualTo(1);
    }

    @Test
    void frischSindLinksDerLetzten72StundenUndBleibenDabei() {
        List<Long> ids = gaeste(3);
        gaeste.neuenLinkSenden(ids.get(0));
        uhr.vor(Duration.ofSeconds(1));
        gaeste.neuenLinkSenden(ids.get(1));
        uhr.vor(Duration.ofHours(72));
        gaeste.neuenLinkSenden(ids.get(2));

        SammelVorschau vorschau = vorschauNeueLinks();

        assertThat(vorschau.frische()).as("genau 72 Stunden zaehlt noch").isEqualTo(2);
        assertThat(vorschau.empfaenger()).isEqualTo(3);
    }

    // ----------------------------------------------------------------------- Hilfen

    /** Gaeste gast1 bis gast{n}@x.ch mit einem Link von vor 4 Tagen; die Mails dazu sind vergessen. */
    private List<Long> mitLink(int anzahl) {
        uhr.stelle(MORGEN.minus(Duration.ofDays(4)));
        List<Long> ids = gaeste(anzahl);
        ids.forEach(gaeste::neuenLinkSenden);
        gesendet.clear();
        uhr.stelle(MORGEN);
        return ids;
    }

    private SammelVorschau vorschauNeueLinks() {
        return sammelversand.vorschau(SammelAuswahl.NEUE_LINKS, Optional.empty());
    }

    private void startenNeueLinks() {
        sammelversand.starten(SammelAuswahl.NEUE_LINKS, vorschauNeueLinks().stand());
    }

    private void setzePasswort(long haushaltId) {
        jdbc.update("UPDATE konto SET passwort_hash = '{noop}x' WHERE id = ?", kontoVon(haushaltId));
    }

    private long linksVon(long haushaltId) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM magic_link WHERE konto_id = ?", Long.class,
                kontoVon(haushaltId));
    }

    private long gueltigeLinks(long haushaltId) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM magic_link WHERE konto_id = ? AND ungueltig = ?"
                + " AND gueltig_bis > ?", Long.class, kontoVon(haushaltId), false, Timestamp.from(uhr.instant()));
    }

    private void korrigiere(long haushaltId, String email) {
        GastAnsicht gast = gaeste.finde(haushaltId).orElseThrow();
        gaeste.aendern(haushaltId, gast.haushaltVersion(), gast.kontoVersion(), daten(email));
    }

    private static void warte(CountDownLatch tor) {
        try {
            assertThat(tor.await(20, TimeUnit.SECONDS)).as("rechtzeitig").isTrue();
        } catch (InterruptedException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void warteKurz() {
        try {
            Thread.sleep(200);
        } catch (InterruptedException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Fuehrt die Aktion in vier Threads gleichzeitig aus; Ergebnis oder Ausnahme je Thread. */
    private static List<Object> gleichzeitig(Callable<Object> aktion) throws Exception {
        int threads = 4;
        CyclicBarrier los = new CyclicBarrier(threads);
        try (ExecutorService pool = Executors.newFixedThreadPool(threads)) {
            DelegatingSecurityContextExecutorService mitAnmeldung = new DelegatingSecurityContextExecutorService(pool);
            List<Future<Object>> laufend = new ArrayList<>();
            for (int i = 0; i < threads; i++) {
                laufend.add(mitAnmeldung.submit(() -> {
                    los.await();
                    try {
                        return aktion.call();
                    } catch (RuntimeException e) {
                        return e;
                    }
                }));
            }
            List<Object> ergebnisse = new ArrayList<>();
            for (Future<Object> f : laufend) {
                ergebnisse.add(f.get());
            }
            return ergebnisse;
        }
    }

    /** Kein {@link RuntimeException}: der Ablauf in {@link Versand} faengt ihn nicht ab, wie ein Prozessende. */
    private static final class Absturz extends Error {
        private static final long serialVersionUID = 1L;
    }

    private void starten() {
        sammelversand.starten(SammelAuswahl.EINLADUNGEN,
                sammelversand.vorschau(SammelAuswahl.EINLADUNGEN, Optional.empty()).stand());
    }

    private Fortschritt stand() {
        return massenversand.fortschritt().orElseThrow();
    }

    private void pruefe(Zustand zustand, int gesendeteMails, int etappe) {
        assertThat(stand()).extracting(Fortschritt::zustand, Fortschritt::gesendet, Fortschritt::etappe)
                .containsExactly(zustand, gesendeteMails, etappe);
    }

    /** Gaeste gast1 bis gast{n}@x.ch; IDs der Haushalte. */
    private List<Long> gaeste(int anzahl) {
        return IntStream.rangeClosed(1, anzahl)
                .mapToObj(i -> gaeste.erfassen(daten("gast" + i + "@x.ch")).id()).toList();
    }

    private static GastDaten daten(String email) {
        return new GastDaten("Muster", "Anna", email, Set.of(Rolle.HOCHZEIT), Sprache.DE);
    }

    private long kontoVon(long haushaltId) {
        return jdbc.queryForObject("SELECT konto_id FROM haushalt WHERE id = ?", Long.class, haushaltId);
    }

    private long anzahl(String tabelle) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM " + tabelle, Long.class);
    }
}
