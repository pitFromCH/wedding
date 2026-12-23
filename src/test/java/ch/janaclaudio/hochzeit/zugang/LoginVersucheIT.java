package ch.janaclaudio.hochzeit.zugang;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ch.janaclaudio.hochzeit.common.LoginWartezeitException;
import ch.janaclaudio.hochzeit.common.Rolle;
import ch.janaclaudio.hochzeit.common.Sprache;
import ch.janaclaudio.hochzeit.testbasis.Testdaten;
import ch.janaclaudio.hochzeit.testbasis.UhrKontext.StellbareUhr;
import ch.janaclaudio.hochzeit.zugang.repository.Konto;
import ch.janaclaudio.hochzeit.zugang.repository.KontoRepository;
import ch.janaclaudio.hochzeit.zugang.repository.LoginStand;
import ch.janaclaudio.hochzeit.zugang.service.Einloesung;
import ch.janaclaudio.hochzeit.zugang.service.KontoDaten;
import ch.janaclaudio.hochzeit.zugang.service.KontoVerwaltung;
import ch.janaclaudio.hochzeit.zugang.service.LinkEinloesung;
import ch.janaclaudio.hochzeit.zugang.service.LoginVersuche;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.LockSupport;
import java.util.function.Supplier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Fehlversuche zaehlen, Wartezeit und Sperre (Story 3.4) gegen eine echte Datenbank, auch mit parallelen
 * Versuchen. Laeuft ueber {@link LoginVersucheMariaDbIT} und {@link LoginVersuchePostgresIT} auf beiden DBs.
 */
@ExtendWith(OutputCaptureExtension.class)
abstract class LoginVersucheIT {

    private static final Instant START = Instant.parse("2027-01-10T12:00:00Z");
    private static final String EMAIL = "anna@x.ch";
    private static final String PASSWORT = "Sonnenblume-42";

    @Autowired
    private LoginVersuche versuche;

    @Autowired
    private AuthenticationProvider login;

    @Autowired
    private KontoVerwaltung verwaltung;

    @Autowired
    private TransactionTemplate transaktion;

    @Autowired
    private LinkEinloesung einloesung;

    @Autowired
    private KontoRepository konten;

    @Autowired
    private PasswordEncoder passwortEncoder;

    @Autowired
    private StellbareUhr uhr;

    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void leer() {
        Testdaten.leereGaeste(jdbc);
        uhr.stelle(START);
    }

    @Test
    void zaehltBisWartezeitUndSperre(CapturedOutput ausgabe) {
        long id = konto(passwortEncoder.encode(PASSWORT));

        assertThat(versuche.fehlversuch(" Anna@X.ch ")).isEqualTo(LoginStand.OFFEN);
        assertThat(versuche.fehlversuch(EMAIL)).isEqualTo(LoginStand.OFFEN);
        assertThat(versuche.fehlversuch(EMAIL)).isEqualTo(LoginStand.WARTEZEIT);
        assertThat(gelesen().getWartezeitBis()).as("UTC, aus der DB").isEqualTo(START.plus(Duration.ofMinutes(5)));

        uhr.vor(Duration.ofSeconds(299));
        assertThat(versuche.stand(EMAIL)).isEqualTo(LoginStand.WARTEZEIT);
        assertThat(versuche.fehlversuch(EMAIL)).isEqualTo(LoginStand.WARTEZEIT);
        assertThat(versuche.erfolg(EMAIL)).as("richtiges Passwort, zu spaet geprueft").contains(LoginStand.WARTEZEIT);
        assertThat(gelesen().getFehlversuche()).isEqualTo(3);

        uhr.vor(Duration.ofSeconds(1));
        assertThat(versuche.stand(EMAIL)).isEqualTo(LoginStand.OFFEN);
        assertThat(versuche.fehlversuch(EMAIL)).isEqualTo(LoginStand.OFFEN);
        assertThat(versuche.fehlversuch(EMAIL)).isEqualTo(LoginStand.GESPERRT);
        assertThat(versuche.erfolg(EMAIL)).contains(LoginStand.GESPERRT);
        assertThat(gelesen().isGesperrt()).isTrue();
        assertThat(gelesen().getFehlversuche()).isEqualTo(5);

        assertThat(ausgabe.getAll())
                .contains("Konto " + id + ": Wartezeit nach 3 Fehlversuchen")
                .contains("Konto " + id + " nach 5 Fehlversuchen gesperrt")
                .doesNotContainIgnoringCase(EMAIL);
    }

    @Test
    void erfolgSetztZurueckUndAendertSonstNichts() {
        konto(passwortEncoder.encode(PASSWORT));
        assertThat(versuche.erfolg(EMAIL)).contains(LoginStand.OFFEN);
        assertThat(gelesen().getVersion()).as("ohne Fehlversuche keine Aenderung").isZero();

        versuche.fehlversuch(EMAIL);
        versuche.fehlversuch(EMAIL);
        assertThat(versuche.erfolg(EMAIL)).contains(LoginStand.OFFEN);
        assertThat(gelesen().getFehlversuche()).isZero();
        assertThat(versuche.fehlversuch(EMAIL)).isEqualTo(LoginStand.OFFEN);
        assertThat(gelesen().getFehlversuche()).isEqualTo(1);
    }

    @Test
    void ohnePasswortUndUnbekanntZaehlenNicht() {
        konto(null);
        for (int i = 0; i < 6; i++) {
            assertThat(versuche.fehlversuch(EMAIL)).isEqualTo(LoginStand.OFFEN);
            assertThat(versuche.fehlversuch("niemand@x.ch")).isEqualTo(LoginStand.OFFEN);
        }
        assertThat(gelesen().getFehlversuche()).isZero();
        assertThat(versuche.stand("niemand@x.ch")).isEqualTo(LoginStand.OFFEN);
        assertThat(versuche.stand(null)).isEqualTo(LoginStand.OFFEN);
        assertThat(versuche.erfolg("niemand@x.ch")).isEmpty();

        // Gesperrt gilt auch ohne Passwort.
        jdbc.update("UPDATE konto SET gesperrt = ? WHERE email = ?", true, EMAIL);
        assertThat(versuche.stand(EMAIL)).isEqualTo(LoginStand.GESPERRT);
    }

    @Test
    void passwortUeberDenLinkHebtDieWartezeitAuf() {
        long id = konto(passwortEncoder.encode(PASSWORT));
        for (int i = 0; i < 3; i++) {
            versuche.fehlversuch(EMAIL);
        }
        link(id);

        assertThat(einloesung.einloesen("token", "Neues-Passwort-7", "Neues-Passwort-7").stand())
                .isEqualTo(Einloesung.Stand.EINGELOEST);

        assertThat(gelesen().getFehlversuche()).isZero();
        assertThat(gelesen().getWartezeitBis()).isNull();
        assertThat(versuche.stand(EMAIL)).isEqualTo(LoginStand.OFFEN);
    }

    @Test
    void paralleleFehlversucheZaehlenEinzeln() throws Exception {
        konto(passwortEncoder.encode(PASSWORT));

        assertThat(parallel(2, () -> versuche.fehlversuch(EMAIL)))
                .containsExactly(LoginStand.OFFEN, LoginStand.OFFEN);

        assertThat(gelesen().getFehlversuche()).isEqualTo(2);
    }

    @Test
    void fuenfParalleleLoginsEndenInDerWartezeitNichtInDerSperre() throws Exception {
        konto(passwortEncoder.encode(PASSWORT));

        List<Class<?>> fehler = parallel(5, () -> {
            try {
                login.authenticate(UsernamePasswordAuthenticationToken.unauthenticated(EMAIL, "falsch-falsch"));
                return Void.class;
            } catch (AuthenticationException e) {
                return e.getClass();
            }
        });

        assertThat(gelesen().getFehlversuche()).isEqualTo(3);
        assertThat(gelesen().isGesperrt()).isFalse();
        assertThat(versuche.stand(EMAIL)).isEqualTo(LoginStand.WARTEZEIT);
        assertThat(Collections.frequency(fehler, LoginWartezeitException.class)).isEqualTo(3);
        assertThat(fehler).doesNotContain(Void.class);
    }

    // ------------------------------------------------ Version und offene Transaktionen

    @Test
    void fehlversuchStoertDasBearbeitenNichtDieSperreSchon() {
        long id = konto(passwortEncoder.encode(PASSWORT));
        long version = gelesen().getVersion();
        KontoDaten daten = new KontoDaten(EMAIL, Set.of(Rolle.HOCHZEIT), Sprache.FR);

        // Wie GaesteVerwaltung.aendern: Das Konto ist schon geladen, wenn der Fehlversuch zaehlt.
        transaktion.executeWithoutResult(t -> alsAdmin(() -> {
            verwaltung.emailVergeben(EMAIL, id);
            eigeneTransaktion().executeWithoutResult(t2 -> versuche.fehlversuch(EMAIL));
            return verwaltung.aendern(id, version, daten);
        }));

        assertThat(gelesen().getSprache()).isEqualTo(Sprache.FR);
        assertThat(gelesen().getFehlversuche()).as("nicht mit altem Stand ueberschrieben").isEqualTo(1);

        long vorSperre = gelesen().getVersion();
        versuche.fehlversuch(EMAIL);
        versuche.fehlversuch(EMAIL);
        uhr.vor(Duration.ofMinutes(5));
        versuche.fehlversuch(EMAIL);
        assertThat(gelesen().getVersion()).isEqualTo(vorSperre);
        assertThat(versuche.fehlversuch(EMAIL)).isEqualTo(LoginStand.GESPERRT);
        assertThat(gelesen().getVersion()).isGreaterThan(vorSperre);
        assertThatThrownBy(() -> alsAdmin(() -> verwaltung.aendern(id, vorSperre, daten)))
                .isInstanceOf(OptimisticLockingFailureException.class);
    }

    @Test
    void erfolgWartetAufDenDrittenFehlversuch() throws Exception {
        kontoMitFehlversuchen(2);

        assertThat(waehrendFehlversuch(LoginStand.WARTEZEIT, () -> versuche.erfolg(EMAIL)))
                .contains(LoginStand.WARTEZEIT);

        assertThat(gelesen().getFehlversuche()).isEqualTo(3);
        assertThat(versuche.stand(EMAIL)).isEqualTo(LoginStand.WARTEZEIT);
    }

    @Test
    void einloesenWartetAufDenDrittenFehlversuchUndSetztZurueck() throws Exception {
        link(kontoMitFehlversuchen(2));

        assertThat(waehrendFehlversuch(LoginStand.WARTEZEIT,
                () -> einloesung.einloesen("token", "Neues-Passwort-7", "Neues-Passwort-7")).stand())
                .isEqualTo(Einloesung.Stand.EINGELOEST);

        assertThat(gelesen().getFehlversuche()).isZero();
        assertThat(gelesen().getWartezeitBis()).isNull();
    }

    @Test
    void sperrenWaehrendDerAutomatischenSperre() throws Exception {
        long id = kontoMitFehlversuchen(4);

        waehrendFehlversuch(LoginStand.GESPERRT, () -> alsAdmin(() -> verwaltung.sperren(id)));

        assertThat(gelesen().isGesperrt()).isTrue();
        assertThat(gelesen().getFehlversuche()).isEqualTo(5);
    }

    @Test
    void reaktivierenWaehrendDerAutomatischenSperre() throws Exception {
        long id = kontoMitFehlversuchen(4);

        waehrendFehlversuch(LoginStand.GESPERRT, () -> alsAdmin(() -> verwaltung.reaktivieren(id)));

        assertThat(gelesen().isGesperrt()).isFalse();
        assertThat(gelesen().getFehlversuche()).isZero();
    }

    @Test
    void loeschenWaehrendDerAutomatischenSperre() throws Exception {
        long id = kontoMitFehlversuchen(4);

        waehrendFehlversuch(LoginStand.GESPERRT, () -> alsAdmin(() -> {
            verwaltung.loeschen(id);
            return null;
        }));

        assertThat(konten.findByEmail(EMAIL)).isEmpty();
    }

    // ----------------------------------------------------------------- Hilfen

    /** Zaehlt Anweisungen anderer Verbindungen, die auf eine Datenbank-Sperre warten. */
    abstract String wartendeSql();

    /**
     * Zaehlt einen Fehlversuch, haelt die Transaktion offen, startet die Aktion in einem zweiten Thread
     * und schreibt erst fest, wenn diese in der Datenbank wartet.
     */
    private <T> T waehrendFehlversuch(LoginStand erwartet, Callable<T> aktion) throws Exception {
        try (ExecutorService pool = Executors.newSingleThreadExecutor()) {
            Future<T> parallel = transaktion.execute(t -> {
                assertThat(versuche.fehlversuch(EMAIL)).isEqualTo(erwartet);
                konten.flush();
                Future<T> gestartet = pool.submit(aktion);
                warteAufSperre(gestartet);
                return gestartet;
            });
            return parallel.get(30, TimeUnit.SECONDS);
        }
    }

    private void warteAufSperre(Future<?> aktion) {
        long ende = System.nanoTime() + Duration.ofSeconds(10).toNanos();
        while (System.nanoTime() < ende) {
            assertThat(aktion.isDone()).as("Aktion wartet nicht auf die Datenbank-Sperre").isFalse();
            // Eigene Transaktion: PostgreSQL friert pg_stat_activity pro Transaktion ein.
            Integer wartend = eigeneTransaktion().execute(
                    t -> jdbc.queryForObject(wartendeSql(), Integer.class));
            if (wartend != null && wartend > 0) {
                return;
            }
            LockSupport.parkNanos(Duration.ofMillis(20).toNanos());
        }
        throw new AssertionError("Aktion wartet nach 10 Sekunden nicht auf die Datenbank-Sperre");
    }

    private TransactionTemplate eigeneTransaktion() {
        TransactionTemplate eigene = new TransactionTemplate(transaktion.getTransactionManager());
        eigene.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        return eigene;
    }

    private static <T> T alsAdmin(Supplier<T> aktion) {
        SecurityContextHolder.getContext().setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                Testdaten.ADMIN_EMAIL, null, AuthorityUtils.createAuthorityList("ROLE_ADMINISTRATOR")));
        try {
            return aktion.get();
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    private long kontoMitFehlversuchen(int anzahl) {
        long id = konto(passwortEncoder.encode(PASSWORT));
        jdbc.update("UPDATE konto SET fehlversuche = ? WHERE id = ?", anzahl, id);
        return id;
    }

    private void link(long konto) {
        jdbc.update("INSERT INTO magic_link (id, konto_id, token_hash, erstellt_am, gueltig_bis, ungueltig, version)"
                        + " VALUES (?, ?, ?, ?, ?, ?, 0)",
                1_000_000, konto, LinkEinloesungIT.sha256("token"), LinkEinloesungIT.utc(START),
                LinkEinloesungIT.utc(START.plus(Duration.ofDays(1))), false);
    }

    private static <T> List<T> parallel(int anzahl, Callable<T> aktion) throws Exception {
        CyclicBarrier start = new CyclicBarrier(anzahl);
        ExecutorService pool = Executors.newFixedThreadPool(anzahl);
        try {
            Callable<T> gleichzeitig = () -> {
                start.await();
                return aktion.call();
            };
            List<T> ergebnisse = new ArrayList<>();
            for (Future<T> f : pool.invokeAll(Collections.nCopies(anzahl, gleichzeitig))) {
                ergebnisse.add(f.get());
            }
            return ergebnisse;
        } finally {
            pool.shutdownNow();
        }
    }

    private long konto(String hash) {
        return konten.save(new Konto(EMAIL, hash, Set.of(Rolle.HOCHZEIT), Sprache.DE, START)).getId();
    }

    private Konto gelesen() {
        return konten.findByEmail(EMAIL).orElseThrow();
    }
}
