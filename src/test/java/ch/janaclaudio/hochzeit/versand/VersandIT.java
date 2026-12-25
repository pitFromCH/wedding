package ch.janaclaudio.hochzeit.versand;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;

import ch.janaclaudio.hochzeit.common.Rolle;
import ch.janaclaudio.hochzeit.common.Sprache;
import ch.janaclaudio.hochzeit.gaeste.service.GaesteFilter;
import ch.janaclaudio.hochzeit.gaeste.service.GaesteVerwaltung;
import ch.janaclaudio.hochzeit.gaeste.service.GastAnsicht;
import ch.janaclaudio.hochzeit.gaeste.service.GastDaten;
import ch.janaclaudio.hochzeit.gaeste.service.LinkErgebnis;
import ch.janaclaudio.hochzeit.gaeste.service.Richtung;
import ch.janaclaudio.hochzeit.gaeste.service.Sortierung;
import ch.janaclaudio.hochzeit.testbasis.Mailpit;
import ch.janaclaudio.hochzeit.testbasis.Testdaten;
import ch.janaclaudio.hochzeit.versand.repository.AuftragStatus;
import ch.janaclaudio.hochzeit.versand.repository.MailAuftrag;
import ch.janaclaudio.hochzeit.versand.repository.MailAuftragRepository;
import ch.janaclaudio.hochzeit.versand.repository.Prioritaet;
import ch.janaclaudio.hochzeit.versand.service.Ausgang;
import ch.janaclaudio.hochzeit.versand.service.Empfaenger;
import ch.janaclaudio.hochzeit.versand.service.Massenversand;
import ch.janaclaudio.hochzeit.versand.service.Versand;
import ch.janaclaudio.hochzeit.zugang.service.KontoVerwaltung;
import ch.janaclaudio.hochzeit.zugang.service.LinkStand;
import jakarta.mail.internet.MimeMessage;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.EnumSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import tools.jackson.databind.JsonNode;

/**
 * Versand-Outbox und Magic Links (Story 3.1) gegen eine echte Datenbank und Mailpit: Sofortversand,
 * Token nur als Hash, Ersetzen aelterer Links, SMTP-Fehler ohne neues Token, Aufraeumen nach dem
 * Neustart, Reihenfolge EINZEL vor MASSE und berechneter Einladungsstatus. Laeuft ueber
 * {@link VersandMariaDbIT} und {@link VersandPostgresIT} auf beiden DBs; der Scheduler laeuft hier nur
 * von Hand (Intervall 1 h).
 */
@WithMockUser(roles = "ADMINISTRATOR")
@ExtendWith(OutputCaptureExtension.class)
abstract class VersandIT {

    private static final Pattern TOKEN = Pattern.compile("https://hochzeit\\.example/link/([A-Za-z0-9_-]{43})");

    @Autowired
    private Versand versand;

    @Autowired
    private Massenversand massenversand;

    @Autowired
    private MailAuftragRepository auftraege;

    @Autowired
    private GaesteVerwaltung gaeste;

    @Autowired
    private KontoVerwaltung konten;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private Mailpit mailpit;

    @MockitoSpyBean
    private JavaMailSender smtp;

    @BeforeEach
    void leer() {
        Testdaten.leereGaeste(jdbc);
        mailpit.leeren();
    }

    // ------------------------------------------------------------ Sofortversand

    @Test
    void sofortversandSendetMailInProfilspracheMitLinkUndSpeichertNurDenHash(CapturedOutput ausgabe) throws Exception {
        long konto = gast("Dubois", "Claire", "claire@example.fr", Sprache.FR);

        assertThat(versand.sendeLinkSofort(konto, "Claire")).isEqualTo(Ausgang.GESENDET);

        List<JsonNode> liste = mailpit.warteAuf(1);
        assertThat(liste).hasSize(1);
        JsonNode mail = mailpit.nachricht(liste.getFirst().path("ID").asString());
        assertThat(mail.path("From").path("Name").asString()).isEqualTo("Jana & Claudio");
        assertThat(mail.path("From").path("Address").asString()).isEqualTo("hochzeit@example.ch");
        assertThat(mail.path("To").get(0).path("Address").asString()).isEqualTo("claire@example.fr");
        assertThat(mail.path("Subject").asString()).isEqualTo("Nous nous marions – votre invitation personnelle");
        String html = mail.path("HTML").asString();
        String text = mail.path("Text").asString();
        assertThat(html)
                .contains("Chère/Cher Claire")
                .contains("Ouvrir l’invitation")
                .contains("valable 14 jours")
                .contains("lang=\"fr-CH\"")
                .contains("src=\"cid:kopfbild\"")
                .doesNotContainPattern("<img[^>]+src=\"(?!cid:)")
                .doesNotContain("??");
        assertThat(text).contains("Chère/Cher Claire").contains("valable 14 jours").doesNotContain("<");

        Matcher link = TOKEN.matcher(text);
        assertThat(link.find()).as("Link im Text-Teil").isTrue();
        String token = link.group(1);
        assertThat(html).contains("href=\"https://hochzeit.example/link/" + token + "\"");

        Map<String, Object> gespeichert = jdbc.queryForMap(
                "SELECT token_hash, ungueltig, eingeloest_am, erstellt_am, gueltig_bis FROM magic_link WHERE konto_id = ?",
                konto);
        assertThat(gespeichert.get("token_hash")).isEqualTo(sha256(token));
        Instant erstellt = zeit(gespeichert.get("erstellt_am"));
        assertThat(Duration.between(erstellt, zeit(gespeichert.get("gueltig_bis")))).isEqualTo(Duration.ofDays(14));
        assertThat(gespeichert.get("eingeloest_am")).isNull();

        Map<String, Object> auftrag = jdbc.queryForMap(
                "SELECT typ, prioritaet, status, konto_id, empfaenger, anrede, inhalt, gesendet_am FROM mail_auftrag");
        assertThat(auftrag.get("typ")).isEqualTo("MAGIC_LINK");
        assertThat(auftrag.get("prioritaet")).isEqualTo("EINZEL");
        assertThat(auftrag.get("status")).isEqualTo("GESENDET");
        assertThat(((Number) auftrag.get("konto_id")).longValue()).isEqualTo(konto);
        assertThat(auftrag.get("empfaenger")).isNull();
        assertThat(auftrag.get("anrede")).isNull();
        assertThat(auftrag.get("inhalt")).isNull();
        assertThat(auftrag.get("gesendet_am")).isNotNull();

        assertThat(ausgabe.getAll()).contains("gesendet").doesNotContain(token).doesNotContainIgnoringCase("claire@");
        assertThat(konten.linkStaende(List.of(konto)).get(konto).zustand()).isEqualTo(LinkStand.Zustand.OFFEN);
    }

    @Test
    void neuerLinkMachtAeltereUngueltig() {
        long konto = gast("Muster", "Anna", "anna@x.ch", Sprache.DE);

        versand.sendeLinkSofort(konto, "Anna");
        versand.sendeLinkSofort(konto, "Anna");

        List<Map<String, Object>> links = jdbc.queryForList(
                "SELECT ungueltig FROM magic_link WHERE konto_id = ? ORDER BY id", konto);
        assertThat(links).extracting(z -> wahr(z.get("ungueltig"))).containsExactly(true, false);
        List<JsonNode> mails = mailpit.warteAuf(2);
        assertThat(mails).hasSize(2);
        assertThat(mailpit.nachricht(mails.getFirst().path("ID").asString()).path("Subject").asString())
                .as("wer schon einen Link hat, bekommt keine zweite Einladung")
                .isEqualTo("Euer neuer Link zu unserer Hochzeit");
        assertThat(mailpit.nachricht(mails.getLast().path("ID").asString()).path("Subject").asString())
                .isEqualTo("Wir heiraten – eure persönliche Einladung");
        String neuesterText = mailpit.nachricht(mails.getFirst().path("ID").asString()).path("Text").asString();
        Matcher neu = Pattern.compile("/link/([A-Za-z0-9_-]{43})").matcher(neuesterText);
        assertThat(neu.find()).isTrue();
        assertThat(jdbc.queryForObject("SELECT ungueltig FROM magic_link WHERE token_hash = ?", Object.class,
                sha256(neu.group(1)))).matches(w -> !wahr(w));
    }

    @Test
    void smtpFehlerErzeugtKeinNeuesTokenUndAlterLinkBleibtGueltig(CapturedOutput ausgabe) {
        long konto = gast("Muster", "Anna", "anna@x.ch", Sprache.DE);
        versand.sendeLinkSofort(konto, "Anna");
        String alterHash = jdbc.queryForObject("SELECT token_hash FROM magic_link WHERE konto_id = ?", String.class,
                konto);
        doThrow(new MailSendException("Verbindung zu anna@x.ch abgelehnt")).when(smtp).send(any(MimeMessage.class));

        assertThat(versand.sendeLinkSofort(konto, "Anna")).isEqualTo(Ausgang.FEHLGESCHLAGEN);

        assertThat(jdbc.queryForList("SELECT token_hash FROM magic_link WHERE konto_id = ?", String.class, konto))
                .containsExactly(alterHash);
        assertThat(wahr(jdbc.queryForObject("SELECT ungueltig FROM magic_link WHERE konto_id = ?", Object.class,
                konto))).isFalse();
        Map<String, Object> fehlgeschlagen = jdbc.queryForMap(
                "SELECT status, fehler, anrede FROM mail_auftrag WHERE status = 'FEHLGESCHLAGEN'");
        assertThat(fehlgeschlagen.get("fehler")).isEqualTo("MailSendException");
        assertThat(fehlgeschlagen.get("anrede")).isEqualTo("Anna");
        assertThat(ausgabe.getAll()).contains("fehlgeschlagen: MailSendException").doesNotContain("anna@x.ch");
        assertThat(konten.linkStaende(List.of(konto)).get(konto).zustand()).isEqualTo(LinkStand.Zustand.OFFEN);
    }

    @Test
    void nichtErreichbarerSmtpWirdFehlgeschlagen() {
        long konto = gast("Muster", "Anna", "anna@x.ch", Sprache.DE);
        doThrow(new MailSendException("Mail server connection failed")).when(smtp).send(any(MimeMessage.class));

        assertThat(versand.sendeLinkSofort(konto, "Anna")).isEqualTo(Ausgang.FEHLGESCHLAGEN);

        assertThat(anzahl("magic_link")).isZero();
        assertThat(konten.linkStaende(List.of(konto)).get(konto).zustand()).isEqualTo(LinkStand.Zustand.KEIN_LINK);
    }

    @Test
    void gesperrtesKontoBekommtKeinenLink() {
        GastAnsicht gast = gaeste.erfassen(new GastDaten("Muster", "Anna", "anna@x.ch", EnumSet.of(Rolle.APERO),
                Sprache.DE));
        long konto = kontoVon(gast.id());
        gaeste.sperren(gast.id());

        // Ueber gaeste: nichts angelegt, nichts gesendet.
        assertThat(gaeste.neuenLinkSenden(gast.id()).ergebnis()).isEqualTo(LinkErgebnis.GESPERRT);
        assertThat(anzahl("mail_auftrag")).isZero();

        // Direkt ueber versand: LinkErzeuger lehnt ab, der Auftrag wird FEHLGESCHLAGEN.
        assertThat(versand.sendeLinkSofort(konto, "Anna")).isEqualTo(Ausgang.FEHLGESCHLAGEN);
        assertThat(jdbc.queryForObject("SELECT fehler FROM mail_auftrag", String.class)).isEqualTo("Konto gesperrt");
        assertThat(anzahl("magic_link")).isZero();
        assertThat(mailpit.nachrichten()).isEmpty();
    }

    @Test
    void unbekanntesKontoWirdFehlgeschlagen() {
        assertThat(versand.sendeLinkSofort(987654L, "Niemand")).isEqualTo(Ausgang.FEHLGESCHLAGEN);
        assertThat(jdbc.queryForObject("SELECT fehler FROM mail_auftrag", String.class)).isEqualTo("Konto unbekannt");
    }

    @Test
    void gastMitPasswortBekommtDenLinkZumZuruecksetzen() {
        GastAnsicht gast = gaeste.erfassen(new GastDaten("Muster", "Anna", "anna@x.ch", EnumSet.of(Rolle.APERO),
                Sprache.DE));
        jdbc.update("UPDATE konto SET passwort_hash = '{noop}x' WHERE id = ?", kontoVon(gast.id()));

        assertThat(gaeste.finde(gast.id()).orElseThrow().einladung()).isEqualTo("PASSWORT_GESETZT");
        assertThat(gaeste.finde(gast.id()).orElseThrow().linkSendbar()).isTrue();
        assertThat(gaeste.neuenLinkSenden(gast.id()).ergebnis()).isEqualTo(LinkErgebnis.GESENDET);
        // Kein Zeitfenster fuer den Administrator: ein zweiter Link geht sofort hinaus und ersetzt den ersten.
        assertThat(gaeste.neuenLinkSenden(gast.id()).ergebnis()).isEqualTo(LinkErgebnis.GESENDET);

        assertThat(jdbc.queryForList("SELECT typ FROM mail_auftrag", String.class))
                .containsExactly("PASSWORT_VERGESSEN", "PASSWORT_VERGESSEN");
        assertThat(jdbc.queryForList("SELECT ungueltig FROM magic_link ORDER BY id", Boolean.class))
                .containsExactly(true, false);
        assertThat(jdbc.queryForObject("SELECT passwort_hash FROM konto WHERE id = ?", String.class,
                kontoVon(gast.id()))).as("altes Passwort gilt bis zum Einloesen").isEqualTo("{noop}x");
        assertThat(gaeste.finde(gast.id()).orElseThrow().einladung()).isEqualTo("PASSWORT_GESETZT");
    }

    @Test
    void direkterVersandAnKontoMitPasswortWirdFehlgeschlagen() {
        long konto = gast("Muster", "Anna", "anna@x.ch", Sprache.DE);
        jdbc.update("UPDATE konto SET passwort_hash = '{noop}x' WHERE id = ?", konto);

        assertThat(versand.sendeLinkSofort(konto, "Anna")).isEqualTo(Ausgang.FEHLGESCHLAGEN);

        assertThat(jdbc.queryForObject("SELECT fehler FROM mail_auftrag", String.class)).isEqualTo("Passwort gesetzt");
        assertThat(anzahl("magic_link")).isZero();
        assertThat(mailpit.nachrichten()).isEmpty();
    }

    @Test
    void neueEmailMachtOffeneLinksUngueltig() {
        GastAnsicht gast = gaeste.erfassen(new GastDaten("Muster", "Anna", "anna@x.ch", EnumSet.of(Rolle.APERO),
                Sprache.DE));
        assertThat(gaeste.neuenLinkSenden(gast.id()).ergebnis()).isEqualTo(LinkErgebnis.GESENDET);
        GastAnsicht offen = gaeste.finde(gast.id()).orElseThrow();
        assertThat(offen.einladung()).isEqualTo("LINK_OFFEN");

        gaeste.aendern(gast.id(), offen.haushaltVersion(), offen.kontoVersion(),
                new GastDaten("Muster", "Anna", "anna.neu@x.ch", EnumSet.of(Rolle.APERO), Sprache.DE));

        assertThat(wahr(jdbc.queryForObject("SELECT ungueltig FROM magic_link", Object.class))).isTrue();
        assertThat(gaeste.finde(gast.id()).orElseThrow().einladung()).isEqualTo("LINK_ABGELAUFEN");
    }

    // -------------------------------------------------- Outbox und Scheduler

    @Test
    void sofortversandWartetAufAuftragDesSchedulers() throws Exception {
        long konto = gast("Muster", "Anna", "anna@x.ch", Sprache.DE);
        long id = versand.neuerLinkAuftrag(konto, "Anna");
        jdbc.update("UPDATE mail_auftrag SET status = 'IN_VERSAND' WHERE id = ?", id);

        CompletableFuture<Ausgang> ausgang = CompletableFuture.supplyAsync(() -> versand.sendeSofort(id));
        Thread.sleep(300);
        assertThat(ausgang).isNotDone();
        jdbc.update("UPDATE mail_auftrag SET status = 'GESENDET' WHERE id = ?", id);

        assertThat(ausgang.get(5, TimeUnit.SECONDS)).isEqualTo(Ausgang.GESENDET);
        assertThat(mailpit.nachrichten()).as("kein zweiter Versand").isEmpty();
    }

    @Test
    void sofortversandGibtNachDerWartezeitAuf() {
        long konto = gast("Muster", "Anna", "anna@x.ch", Sprache.DE);
        long id = versand.neuerLinkAuftrag(konto, "Anna");
        jdbc.update("UPDATE mail_auftrag SET status = 'IN_VERSAND' WHERE id = ?", id);

        long start = System.nanoTime();
        assertThat(versand.sendeSofort(id)).as("Ausgang steht nicht fest").isEqualTo(Ausgang.OFFEN);
        assertThat(Duration.ofNanos(System.nanoTime() - start)).isGreaterThanOrEqualTo(Duration.ofSeconds(2));
        assertThat(auftraege.findById(id).orElseThrow().getStatus()).isEqualTo(AuftragStatus.IN_VERSAND);
    }

    @Test
    void auftragWirdNurEinmalBeansprucht() {
        long konto = gast("Muster", "Anna", "anna@x.ch", Sprache.DE);
        long id = versand.neuerLinkAuftrag(konto, "Anna");

        assertThat(versand.sendeSofort(id)).isEqualTo(Ausgang.GESENDET);
        // Zweiter Versuch: nicht mehr OFFEN, kein zweiter Versand, Ausgang aus der Outbox.
        assertThat(versand.sendeSofort(id)).isEqualTo(Ausgang.GESENDET);

        assertThat(mailpit.warteAuf(1)).hasSize(1);
        assertThat(anzahl("magic_link")).isEqualTo(1);
    }

    @Test
    void neustartSetztHaengendeAuftraegeAufFehlgeschlagen() {
        long konto = gast("Muster", "Anna", "anna@x.ch", Sprache.DE);
        long haengend = versand.neuerLinkAuftrag(konto, "Anna");
        jdbc.update("UPDATE mail_auftrag SET status = 'IN_VERSAND' WHERE id = ?", haengend);

        assertThat(versand.raeumeNachNeustartAuf()).isEqualTo(1);
        assertThat(versand.sendeOffene()).isZero();

        MailAuftrag auftrag = auftraege.findById(haengend).orElseThrow();
        assertThat(auftrag.getStatus()).isEqualTo(AuftragStatus.FEHLGESCHLAGEN);
        assertThat(auftrag.getFehler()).isEqualTo("Abgebrochen durch Neustart");
        assertThat(mailpit.nachrichten()).isEmpty();
        assertThat(versand.sendeSofort(haengend)).isEqualTo(Ausgang.FEHLGESCHLAGEN);
    }

    @Test
    void schedulerSendetEinzelVorMasseUndLeertDenInhalt() {
        long masseKonto = gast("Masse", "Max", "max@x.ch", Sprache.DE);
        long einzelKonto = gast("Einzel", "Eva", "eva@x.ch", Sprache.EN);
        long lauf = massenversand.starteEinladungen(List.of(new Empfaenger(masseKonto, "Max")));
        long masse = jdbc.queryForObject("SELECT id FROM mail_auftrag WHERE lauf_id = ?", Long.class, lauf);
        long einzel = versand.neuerLinkAuftrag(einzelKonto, "Eva");

        assertThat(versand.sendeOffene()).isEqualTo(2);

        for (long id : new long[] {masse, einzel}) {
            MailAuftrag auftrag = auftraege.findById(id).orElseThrow();
            assertThat(auftrag.getStatus()).isEqualTo(AuftragStatus.GESENDET);
            assertThat(auftrag.getAnrede()).isNull();
            assertThat(auftrag.getInhalt()).isNull();
        }
        assertThat(auftraege.findById(masse).orElseThrow().getPrioritaet()).isEqualTo(Prioritaet.MASSE);
        Long linkEinzel = jdbc.queryForObject("SELECT id FROM magic_link WHERE konto_id = ?", Long.class, einzelKonto);
        Long linkMasse = jdbc.queryForObject("SELECT id FROM magic_link WHERE konto_id = ?", Long.class, masseKonto);
        assertThat(linkEinzel).as("EINZEL zuerst gesendet").isLessThan(linkMasse);
        List<JsonNode> mails = mailpit.warteAuf(2);
        assertThat(mails).extracting(m -> m.path("Subject").asString())
                .contains("We’re getting married – your personal invitation");
        assertThat(versand.sendeOffene()).isZero();
    }

    // ------------------------------------------------- Einladungsstatus

    @Test
    void statusWirdAusZugangBerechnet() {
        GastAnsicht gast = gaeste.erfassen(new GastDaten("Muster", "Anna", "anna@x.ch", EnumSet.of(Rolle.APERO),
                Sprache.DE));
        assertThat(gast.einladung()).isEqualTo("NICHT_EINGELADEN");
        assertThat(gast.linkSendbar()).isTrue();

        assertThat(gaeste.neuenLinkSenden(gast.id()))
                .satisfies(e -> assertThat(e.ergebnis()).isEqualTo(LinkErgebnis.GESENDET))
                .satisfies(e -> assertThat(e.anzeigename()).isEqualTo("Anna Muster"));
        GastAnsicht offen = liste().getFirst();
        assertThat(offen.einladung()).isEqualTo("LINK_OFFEN");
        assertThat(offen.resttage()).isEqualTo(14);
        assertThat(gaeste.liste(GaesteFilter.NICHT_EINGELADEN, "", Sortierung.HAUSHALT, Richtung.AUF).gaeste())
                .isEmpty();

        jdbc.update("UPDATE magic_link SET gueltig_bis = ?, erstellt_am = ?",
                java.sql.Timestamp.from(Instant.now().minus(Duration.ofDays(1))),
                java.sql.Timestamp.from(Instant.now().minus(Duration.ofDays(15))));
        GastAnsicht abgelaufen = liste().getFirst();
        assertThat(abgelaufen.einladung()).isEqualTo("LINK_ABGELAUFEN");
        assertThat(abgelaufen.resttage()).isZero();
        assertThat(abgelaufen.linkSendbar()).isTrue();

        // Loeschen entfernt auch die Links des Kontos.
        gaeste.loeschen(gast.id());
        assertThat(anzahl("magic_link")).isZero();
    }

    // ----------------------------------------------------------------- Hilfen

    private List<GastAnsicht> liste() {
        return gaeste.liste(GaesteFilter.ALLE, "", Sortierung.HAUSHALT, Richtung.AUF).gaeste();
    }

    private long gast(String name, String vorname, String email, Sprache sprache) {
        GastAnsicht gast = gaeste.erfassen(new GastDaten(name, vorname, email, EnumSet.of(Rolle.HOCHZEIT), sprache));
        return kontoVon(gast.id());
    }

    private long kontoVon(long haushaltId) {
        return jdbc.queryForObject("SELECT konto_id FROM haushalt WHERE id = ?", Long.class, haushaltId);
    }

    private long anzahl(String tabelle) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM " + tabelle, Long.class);
    }

    private static boolean wahr(Object wert) {
        return wert instanceof Boolean b ? b : ((Number) wert).intValue() != 0;
    }

    private static Instant zeit(Object wert) {
        return wert instanceof java.sql.Timestamp t ? t.toInstant() : ((java.time.LocalDateTime) wert)
                .toInstant(java.time.ZoneOffset.UTC);
    }

    static String sha256(String token) throws IllegalStateException {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
