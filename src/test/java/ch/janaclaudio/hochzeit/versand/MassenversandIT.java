package ch.janaclaudio.hochzeit.versand;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;

import ch.janaclaudio.hochzeit.common.Rolle;
import ch.janaclaudio.hochzeit.common.Sprache;
import ch.janaclaudio.hochzeit.gaeste.service.Einladungen;
import ch.janaclaudio.hochzeit.gaeste.service.EmpfaengerGeaendertException;
import ch.janaclaudio.hochzeit.gaeste.service.GaesteVerwaltung;
import ch.janaclaudio.hochzeit.gaeste.service.GastDaten;
import ch.janaclaudio.hochzeit.testbasis.Testdaten;
import ch.janaclaudio.hochzeit.testbasis.UhrKontext.StellbareUhr;
import ch.janaclaudio.hochzeit.versand.service.Ausgang;
import ch.janaclaudio.hochzeit.versand.service.Empfaenger;
import ch.janaclaudio.hochzeit.versand.service.Fortschritt;
import ch.janaclaudio.hochzeit.versand.service.Fortschritt.EtappenZustand;
import ch.janaclaudio.hochzeit.versand.service.Fortschritt.Zustand;
import ch.janaclaudio.hochzeit.versand.service.LaufAktivException;
import ch.janaclaudio.hochzeit.versand.service.Massenversand;
import ch.janaclaudio.hochzeit.versand.service.Versand;
import jakarta.mail.Message;
import jakarta.mail.internet.MimeMessage;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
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
 * Massenlauf (Story 3.6) gegen eine echte Datenbank mit stellbarer Uhr: Etappen zu 3, Pause 1 Minute,
 * Tageskontingent 8. SMTP ist ersetzt und merkt sich die Empfaenger in der Reihenfolge des Versands. Laeuft
 * ueber {@link MassenversandMariaDbIT} und {@link MassenversandPostgresIT}; der Scheduler laeuft nur von Hand.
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
    private Einladungen einladungen;

    @Autowired
    private GaesteVerwaltung gaeste;

    @Autowired
    private StellbareUhr uhr;

    @Autowired
    private JdbcTemplate jdbc;

    @MockitoSpyBean
    private JavaMailSender smtp;

    private final List<String> gesendet = Collections.synchronizedList(new ArrayList<>());

    /** Laeuft nach jeder gesendeten Mail (z. B. um mitten in einer Etappe etwas auszuloesen). */
    private Runnable nachJederMail = () -> { };

    @BeforeEach
    void leer() {
        Testdaten.leereGaeste(jdbc);
        uhr.stelle(MORGEN);
        doAnswer(aufruf -> {
            MimeMessage mail = aufruf.getArgument(0);
            String adresse = mail.getRecipients(Message.RecipientType.TO)[0].toString();
            if (adresse.startsWith("kaputt")) {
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
        assertThat(massenversand.sendeTestmail("admin@x.ch", Sprache.DE, "Eva")).isEqualTo(Ausgang.GESENDET);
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
        assertThat(einladungen.vorschau(Optional.empty()).empfaenger()).isEqualTo(1);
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
        String stand = einladungen.vorschau(Optional.empty()).stand();
        gaeste.loeschen(ids.get(0));
        gaeste.erfassen(daten("neu@x.ch"));

        assertThatThrownBy(() -> einladungen.starten(stand)).isInstanceOf(EmpfaengerGeaendertException.class);
        assertThatThrownBy(() -> einladungen.starten(null)).isInstanceOf(EmpfaengerGeaendertException.class);
        assertThat(anzahl("mail_lauf")).isZero();
        assertThat(anzahl("mail_auftrag")).isZero();
    }

    // ------------------------------------------------------------------ nur ein Lauf

    @Test
    void zweiGleichzeitigeKlicksStartenNurEinenLauf() throws Exception {
        gaeste(5);
        String stand = einladungen.vorschau(Optional.empty()).stand();

        List<Object> ergebnisse = gleichzeitig(() -> {
            einladungen.starten(stand);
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

    // ----------------------------------------------------------------------- Hilfen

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
        einladungen.starten(einladungen.vorschau(Optional.empty()).stand());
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
