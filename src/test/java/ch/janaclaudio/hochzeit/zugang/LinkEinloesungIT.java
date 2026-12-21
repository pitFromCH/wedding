package ch.janaclaudio.hochzeit.zugang;

import static org.assertj.core.api.Assertions.assertThat;

import ch.janaclaudio.hochzeit.common.Rolle;
import ch.janaclaudio.hochzeit.common.Sprache;
import ch.janaclaudio.hochzeit.testbasis.Testdaten;
import ch.janaclaudio.hochzeit.zugang.repository.Konto;
import ch.janaclaudio.hochzeit.zugang.repository.KontoRepository;
import ch.janaclaudio.hochzeit.zugang.service.Einloesung;
import ch.janaclaudio.hochzeit.zugang.service.LinkEinloesung;
import ch.janaclaudio.hochzeit.zugang.service.PasswortFehler;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * Passwort ueber den Magic Link setzen (Story 3.2) gegen eine echte Datenbank: gueltig, abgelaufen,
 * ersetzt, eingeloest, unbekannt, gesperrt, doppeltes Einloesen, Passwortregeln und das Ungueltig-
 * machen der uebrigen Links. Laeuft ueber {@link LinkEinloesungMariaDbIT} und
 * {@link LinkEinloesungPostgresIT} auf beiden DBs. Links mit bekanntem Token werden per JDBC angelegt.
 */
@ExtendWith(OutputCaptureExtension.class)
abstract class LinkEinloesungIT {

    static final String TOKEN = "Tok3n-zum-Testen_abcdefghijklmnopqrstuvwxyz0";
    private static final String PASSWORT = "Sonnenblume-42";

    @Autowired
    private LinkEinloesung einloesung;

    @Autowired
    private KontoRepository konten;

    @Autowired
    private PasswordEncoder passwortEncoder;

    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void leer() {
        Testdaten.leereGaeste(jdbc);
    }

    // ----------------------------------------------------------------- Pruefen

    @Test
    void gueltigerLinkInProfilsprache() {
        long konto = konto("claire@example.fr", Sprache.FR);
        link(konto, TOKEN, Duration.ofDays(14));

        Einloesung ergebnis = einloesung.pruefe(TOKEN);

        assertThat(ergebnis.stand()).isEqualTo(Einloesung.Stand.GUELTIG);
        assertThat(ergebnis.sprache()).isEqualTo(Sprache.FR);
        assertThat(ergebnis.benutzer()).isNull();
    }

    @Test
    void abgelaufenEingeloestErsetztUnbekanntSindUngueltig() {
        long konto = konto("anna@x.ch", Sprache.DE);
        link(konto, "abgelaufen", Duration.ofMinutes(-1));
        link(konto, "eingeloest", Duration.ofDays(3));
        jdbc.update("UPDATE magic_link SET eingeloest_am = ? WHERE token_hash = ?", utc(Instant.now()),
                sha256("eingeloest"));
        link(konto, "ersetzt", Duration.ofDays(3));
        jdbc.update("UPDATE magic_link SET ungueltig = ? WHERE token_hash = ?", true, sha256("ersetzt"));

        for (String token : new String[] {"abgelaufen", "eingeloest", "ersetzt", "unbekannt", "", " ", null,
                "x".repeat(500)}) {
            assertThat(einloesung.pruefe(token).stand()).as(String.valueOf(token)).isEqualTo(Einloesung.Stand.UNGUELTIG);
            assertThat(einloesung.pruefe(token).sprache()).isNull();
            assertThat(einloesung.einloesen(token, PASSWORT, PASSWORT).stand()).isEqualTo(Einloesung.Stand.UNGUELTIG);
        }
        assertThat(passwortHash(konto)).isNull();
    }

    @Test
    void gesperrtesKontoKannKeinPasswortSetzen(CapturedOutput ausgabe) {
        long konto = konto("gesperrt@x.ch", Sprache.IT);
        jdbc.update("UPDATE konto SET gesperrt = ? WHERE id = ?", true, konto);
        link(konto, TOKEN, Duration.ofDays(14));

        assertThat(einloesung.pruefe(TOKEN).stand()).isEqualTo(Einloesung.Stand.GESPERRT);
        assertThat(einloesung.pruefe(TOKEN).sprache()).isEqualTo(Sprache.IT);
        Einloesung ergebnis = einloesung.einloesen(TOKEN, PASSWORT, PASSWORT);

        assertThat(ergebnis.stand()).isEqualTo(Einloesung.Stand.GESPERRT);
        assertThat(passwortHash(konto)).isNull();
        assertThat(eingeloest(TOKEN)).isNull();
        assertThat(ausgabe.getAll()).contains("Konto " + konto).doesNotContain(TOKEN, "gesperrt@x.ch");
    }

    // ---------------------------------------------------------------- Einloesen

    @Test
    void einloesenSetztPasswortUndMachtAndereLinksUngueltig(CapturedOutput ausgabe) {
        long konto = konto("anna@x.ch", Sprache.DE);
        long anderes = konto("bruno@x.ch", Sprache.DE);
        link(konto, "aelter", Duration.ofDays(2));
        link(konto, TOKEN, Duration.ofDays(14));
        link(anderes, "fremd", Duration.ofDays(14));
        // "aelter" ist noch nicht ersetzt (z. B. aus einem Rennen) und wird beim Einloesen ungueltig.

        Einloesung ergebnis = einloesung.einloesen(TOKEN, PASSWORT, PASSWORT);

        assertThat(ergebnis.stand()).isEqualTo(Einloesung.Stand.EINGELOEST);
        assertThat(ergebnis.benutzer().getUsername()).isEqualTo("anna@x.ch");
        assertThat(ergebnis.benutzer().getPassword()).as("ohne Hash").isNull();
        assertThat(ergebnis.benutzer().getAuthorities()).extracting(a -> a.getAuthority())
                .containsExactly("ROLE_HOCHZEIT");
        String hash = passwortHash(konto);
        assertThat(hash).startsWith("{bcrypt}");
        assertThat(passwortEncoder.matches(PASSWORT, hash)).isTrue();
        assertThat(eingeloest(TOKEN)).isNotNull();
        assertThat(wahr(jdbc.queryForObject("SELECT ungueltig FROM magic_link WHERE token_hash = ?", Object.class,
                sha256(TOKEN)))).as("eingeloester Link bleibt nur eingeloest").isFalse();
        assertThat(wahr(jdbc.queryForObject("SELECT ungueltig FROM magic_link WHERE token_hash = ?", Object.class,
                sha256("aelter")))).isTrue();
        assertThat(wahr(jdbc.queryForObject("SELECT ungueltig FROM magic_link WHERE token_hash = ?", Object.class,
                sha256("fremd")))).as("fremdes Konto unberuehrt").isFalse();

        // Zweites Einloesen mit demselben Token: ungueltig, Passwort bleibt.
        assertThat(einloesung.einloesen(TOKEN, "Ganz-anderes-99", "Ganz-anderes-99").stand())
                .isEqualTo(Einloesung.Stand.UNGUELTIG);
        assertThat(passwortHash(konto)).isEqualTo(hash);
        assertThat(einloesung.pruefe(TOKEN).stand()).isEqualTo(Einloesung.Stand.UNGUELTIG);

        assertThat(ausgabe.getAll()).contains("Passwort fuer Konto " + konto + " gesetzt")
                .doesNotContain(TOKEN, PASSWORT, "anna@x.ch");
    }

    @Test
    void gleichzeitigesEinloesenGelingtNurEinmal() throws Exception {
        long konto = konto("anna@x.ch", Sprache.DE);
        link(konto, TOKEN, Duration.ofDays(14));

        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Callable<Einloesung> versuch = () -> einloesung.einloesen(TOKEN, PASSWORT, PASSWORT);
            List<Future<Einloesung>> ergebnisse = pool.invokeAll(List.of(versuch, versuch));
            List<Einloesung.Stand> staende = new ArrayList<>();
            for (Future<Einloesung> f : ergebnisse) {
                try {
                    staende.add(f.get().stand());
                } catch (ExecutionException e) {
                    // Nur eine gleichzeitige Aenderung am Konto (optimistisches Sperren) zaehlt als
                    // Fehlschlag; alles andere (z. B. Deadlock) laesst den Test scheitern.
                    if (!(e.getCause() instanceof OptimisticLockingFailureException)) {
                        throw e;
                    }
                    staende.add(Einloesung.Stand.UNGUELTIG);
                }
            }
            assertThat(staende).containsExactlyInAnyOrder(Einloesung.Stand.EINGELOEST, Einloesung.Stand.UNGUELTIG);
        } finally {
            pool.shutdownNow();
        }
        assertThat(passwortEncoder.matches(PASSWORT, passwortHash(konto))).isTrue();
    }

    @Test
    void passwortRegelnSpeichernNichtsUndLinkBleibtGueltig() {
        long konto = konto("anna@x.ch", Sprache.DE);
        link(konto, TOKEN, Duration.ofDays(14));

        assertThat(einloesung.einloesen(TOKEN, "kurz", "kurz").fehler()).containsExactly(PasswortFehler.ZU_KURZ);
        assertThat(einloesung.einloesen(TOKEN, "123456789", "123456789").fehler())
                .containsExactly(PasswortFehler.ZU_KURZ);
        assertThat(einloesung.einloesen(TOKEN, PASSWORT, PASSWORT + "x").fehler())
                .containsExactly(PasswortFehler.UNGLEICH);
        assertThat(einloesung.einloesen(TOKEN, "kurz", "anders").fehler())
                .containsExactlyInAnyOrder(PasswortFehler.ZU_KURZ, PasswortFehler.UNGLEICH);
        assertThat(einloesung.einloesen(TOKEN, null, null).fehler()).containsExactly(PasswortFehler.ZU_KURZ);
        String zuLang = "ä".repeat(37); // 74 Bytes UTF-8, 37 Zeichen
        assertThat(einloesung.einloesen(TOKEN, zuLang, zuLang).fehler()).containsExactly(PasswortFehler.ZU_LANG);
        Einloesung fehler = einloesung.einloesen(TOKEN, "a".repeat(73), "a".repeat(73));
        assertThat(fehler.stand()).isEqualTo(Einloesung.Stand.PASSWORT_UNGUELTIG);
        assertThat(fehler.sprache()).isEqualTo(Sprache.DE);

        assertThat(passwortHash(konto)).isNull();
        assertThat(eingeloest(TOKEN)).isNull();
        assertThat(einloesung.pruefe(TOKEN).stand()).isEqualTo(Einloesung.Stand.GUELTIG);

        // Genau 10 Zeichen (auch mit Umlauten) und genau 72 Bytes sind erlaubt.
        String grenze = "ä".repeat(36);
        assertThat(einloesung.einloesen(TOKEN, grenze, grenze).stand()).isEqualTo(Einloesung.Stand.EINGELOEST);
        assertThat(passwortEncoder.matches(grenze, passwortHash(konto))).isTrue();
        long zweites = konto("bruno@x.ch", Sprache.DE);
        link(zweites, "zehn", Duration.ofDays(1));
        assertThat(einloesung.einloesen("zehn", "äöüäöüäöüä", "äöüäöüäöüä").stand())
                .isEqualTo(Einloesung.Stand.EINGELOEST);
    }

    // ----------------------------------------------------------------- Hilfen

    private long konto(String email, Sprache sprache) {
        return konten.save(new Konto(email, null, Set.of(Rolle.HOCHZEIT), sprache, Instant.now())).getId();
    }

    private void link(long konto, String token, Duration gueltig) {
        Instant jetzt = Instant.now();
        jdbc.update("INSERT INTO magic_link (id, konto_id, token_hash, erstellt_am, gueltig_bis, ungueltig, version)"
                        + " VALUES (?, ?, ?, ?, ?, ?, 0)",
                naechsteId(), konto, sha256(token), utc(jetzt.minus(Duration.ofDays(1))), utc(jetzt.plus(gueltig)),
                false);
    }

    /** Zeitpunkt als UTC-Wandzeit, wie Hibernate ihn speichert ({@code hibernate.jdbc.time_zone: UTC}). */
    static LocalDateTime utc(Instant zeitpunkt) {
        return LocalDateTime.ofInstant(zeitpunkt, ZoneOffset.UTC);
    }

    private long naechsteId() {
        Long max = jdbc.queryForObject("SELECT MAX(id) FROM magic_link", Long.class);
        return (max == null ? 0 : max) + 1_000_000;
    }

    private String passwortHash(long konto) {
        return jdbc.queryForObject("SELECT passwort_hash FROM konto WHERE id = ?", String.class, konto);
    }

    private Object eingeloest(String token) {
        Map<String, Object> zeile = jdbc.queryForMap("SELECT eingeloest_am FROM magic_link WHERE token_hash = ?",
                sha256(token));
        return zeile.get("eingeloest_am");
    }

    private static boolean wahr(Object wert) {
        return wert instanceof Boolean b ? b : ((Number) wert).intValue() != 0;
    }

    static String sha256(String token) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
