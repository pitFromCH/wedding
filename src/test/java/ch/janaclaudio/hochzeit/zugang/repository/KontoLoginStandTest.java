package ch.janaclaudio.hochzeit.zugang.repository;

import static org.assertj.core.api.Assertions.assertThat;

import ch.janaclaudio.hochzeit.common.Rolle;
import ch.janaclaudio.hochzeit.common.Sprache;
import java.time.Duration;
import java.time.Instant;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** Zustandslogik der Fehlversuche am {@link Konto} (Story 3.4), ohne Datenbank. */
class KontoLoginStandTest {

    private static final Instant START = Instant.parse("2027-01-10T12:00:00Z");
    private static final Duration FUENF_MINUTEN = Duration.ofMinutes(5);

    private final Konto konto = new Konto("anna@x.ch", "{noop}x", Set.of(Rolle.HOCHZEIT), Sprache.DE, START);

    @Test
    void dritterFehlversuchBeginntWartezeitGenauFuenfMinuten() {
        assertThat(konto.fehlversuch(START, true)).isEqualTo(LoginStand.OFFEN);
        assertThat(konto.fehlversuch(START, true)).isEqualTo(LoginStand.OFFEN);
        assertThat(konto.fehlversuch(START, true)).isEqualTo(LoginStand.WARTEZEIT);

        Instant ende = START.plus(FUENF_MINUTEN);
        assertThat(konto.getWartezeitBis()).isEqualTo(ende);
        assertThat(konto.loginStand(START)).isEqualTo(LoginStand.WARTEZEIT);
        assertThat(konto.loginStand(ende.minusNanos(1))).isEqualTo(LoginStand.WARTEZEIT);
        assertThat(konto.loginStand(ende)).isEqualTo(LoginStand.OFFEN);
    }

    @Test
    void versucheInDerWartezeitZaehlenNichtUndVerlaengernNicht() {
        dreimalFalsch();

        assertThat(konto.fehlversuch(START.plusSeconds(299), true)).isEqualTo(LoginStand.WARTEZEIT);

        assertThat(konto.getFehlversuche()).isEqualTo(3);
        assertThat(konto.getWartezeitBis()).isEqualTo(START.plus(FUENF_MINUTEN));
    }

    @Test
    void vierterOhneWartezeitFuenfterSperrt() {
        dreimalFalsch();
        Instant danach = START.plus(FUENF_MINUTEN);

        assertThat(konto.fehlversuch(danach, true)).isEqualTo(LoginStand.OFFEN);
        assertThat(konto.getWartezeitBis()).isNull();
        assertThat(konto.fehlversuch(danach, true)).isEqualTo(LoginStand.GESPERRT);
        assertThat(konto.isGesperrt()).isTrue();

        // Gesperrt zaehlt nicht weiter und endet nicht von selbst.
        assertThat(konto.fehlversuch(danach.plus(Duration.ofDays(1)), true)).isEqualTo(LoginStand.GESPERRT);
        assertThat(konto.getFehlversuche()).isEqualTo(5);
    }

    @Test
    void nichtSperrbaresKontoWartetNachJedemWeiterenVersuch() {
        Instant jetzt = START;
        konto.fehlversuch(jetzt, false);
        konto.fehlversuch(jetzt, false);
        for (int versuch = 3; versuch <= 8; versuch++) {
            assertThat(konto.fehlversuch(jetzt, false)).as("Versuch " + versuch).isEqualTo(LoginStand.WARTEZEIT);
            assertThat(konto.getFehlversuche()).isEqualTo(versuch);
            jetzt = jetzt.plus(FUENF_MINUTEN);
            assertThat(konto.loginStand(jetzt)).isEqualTo(LoginStand.OFFEN);
        }
        assertThat(konto.isGesperrt()).isFalse();
    }

    @Test
    void zuruecksetzenPasswortUndReaktivierenBeginnenNeu() {
        dreimalFalsch();
        konto.fehlversucheZuruecksetzen();
        pruefeNeu();

        dreimalFalsch();
        konto.setzePasswort("{noop}neu");
        pruefeNeu();

        dreimalFalsch();
        konto.sperren();
        assertThat(konto.loginStand(START)).as("Sperre vor Wartezeit").isEqualTo(LoginStand.GESPERRT);
        konto.reaktivieren();
        pruefeNeu();
    }

    private void dreimalFalsch() {
        for (int i = 0; i < 3; i++) {
            konto.fehlversuch(START, true);
        }
    }

    private void pruefeNeu() {
        assertThat(konto.getFehlversuche()).isZero();
        assertThat(konto.getWartezeitBis()).isNull();
        assertThat(konto.loginStand(START)).isEqualTo(LoginStand.OFFEN);
    }
}
