package ch.janaclaudio.hochzeit.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import ch.janaclaudio.hochzeit.common.HochzeitsZiel.Phase;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

/** Countdown-Ziel: Zuercher Offset, Phasen und Tagesgrenzen (00:00 und 24:00 Zuerich). */
class HochzeitsZielTest {

    private static final LocalDateTime HOCHZEIT = LocalDateTime.of(2027, 8, 7, 0, 0);

    private static HochzeitsZiel ziel(LocalDateTime ziel, String jetztUtc) {
        return new HochzeitsZiel(ziel, Clock.fixed(Instant.parse(jetztUtc), ZoneOffset.UTC));
    }

    @Test
    void zielMitSommerzeitOffset() {
        HochzeitsZiel ziel = ziel(HOCHZEIT, "2026-12-12T10:00:00Z");

        assertThat(ziel.zeitpunktIso()).isEqualTo("2027-08-07T00:00+02:00");
        assertThat(ziel.tagesendeIso()).isEqualTo("2027-08-08T00:00+02:00");
        assertThat(ziel.zeitpunkt().toInstant()).isEqualTo(Instant.parse("2027-08-06T22:00:00Z"));
        assertThat(ziel.tag()).isEqualTo(LocalDate.of(2027, 8, 7));
    }

    @Test
    void zielImWinterMitWinterzeitOffset() {
        HochzeitsZiel ziel = ziel(LocalDateTime.of(2027, 1, 9, 14, 30), "2026-12-12T10:00:00Z");

        assertThat(ziel.zeitpunktIso()).isEqualTo("2027-01-09T14:30+01:00");
        assertThat(ziel.tagesendeIso()).isEqualTo("2027-01-10T00:00+01:00");
    }

    @Test
    void phasenAnDenTagesgrenzenZuerich() {
        // 00:00 Zuerich = 22:00 UTC am Vortag; 24:00 Zuerich = 22:00 UTC am Zieltag.
        assertThat(ziel(HOCHZEIT, "2026-12-12T10:00:00Z").phase()).isEqualTo(Phase.VORHER);
        assertThat(ziel(HOCHZEIT, "2027-08-06T21:59:59Z").phase()).isEqualTo(Phase.VORHER);
        assertThat(ziel(HOCHZEIT, "2027-08-06T22:00:00Z").phase()).isEqualTo(Phase.HEUTE);
        assertThat(ziel(HOCHZEIT, "2027-08-07T12:00:00Z").phase()).isEqualTo(Phase.HEUTE);
        assertThat(ziel(HOCHZEIT, "2027-08-07T21:59:59Z").phase()).isEqualTo(Phase.HEUTE);
        assertThat(ziel(HOCHZEIT, "2027-08-07T22:00:00Z").phase()).isEqualTo(Phase.DANACH);
        assertThat(ziel(HOCHZEIT, "2030-01-01T00:00:00Z").phase()).isEqualTo(Phase.DANACH);
    }

    @Test
    void zielAmNachmittagZaehltBisZurUhrzeit() {
        LocalDateTime nachmittag = LocalDateTime.of(2027, 8, 7, 14, 0);

        assertThat(ziel(nachmittag, "2027-08-07T11:59:59Z").phase()).isEqualTo(Phase.VORHER);
        assertThat(ziel(nachmittag, "2027-08-07T12:00:00Z").phase()).isEqualTo(Phase.HEUTE);
        assertThat(ziel(nachmittag, "2027-08-07T22:00:00Z").phase()).isEqualTo(Phase.DANACH);
    }

    @Test
    void ohneZielOderUhrKeinStart() {
        Clock uhr = Clock.systemUTC();
        assertThatNullPointerException().isThrownBy(() -> new HochzeitsZiel(null, uhr));
        assertThatNullPointerException().isThrownBy(() -> new HochzeitsZiel(HOCHZEIT, null));
    }

    @Test
    void datumInAllenSprachen() {
        LocalDate tag = LocalDate.of(2027, 8, 7);

        assertThat(Sprache.DE.datumsformat().format(tag)).isEqualTo("Samstag, 7. August 2027");
        assertThat(Sprache.FR.datumsformat().format(tag)).isEqualTo("samedi 7 août 2027");
        assertThat(Sprache.IT.datumsformat().format(tag)).isEqualTo("sabato 7 agosto 2027");
        assertThat(Sprache.EN.datumsformat().format(tag)).isEqualTo("Saturday 7 August 2027");
    }

    @Test
    void zielWirdAusDerKonfigurationGebunden() {
        new ApplicationContextRunner()
                .withUserConfiguration(HochzeitsKonfiguration.class)
                .withPropertyValues("hochzeit.ziel=2027-08-07T14:30")
                .run(kontext -> assertThat(kontext.getBean(HochzeitsZiel.class).zeitpunktIso())
                        .isEqualTo("2027-08-07T14:30+02:00"));
    }

    @Test
    void ohneKonfigurationGiltDieVorgabe() {
        new ApplicationContextRunner()
                .withUserConfiguration(HochzeitsKonfiguration.class)
                .run(kontext -> assertThat(kontext.getBean(HochzeitsZiel.class).zeitpunktIso())
                        .isEqualTo("2027-08-07T00:00+02:00"));
    }

    @Test
    void konfigurationLiefertSystemuhrInZuerich() {
        HochzeitsKonfiguration konfiguration = new HochzeitsKonfiguration();
        Clock uhr = konfiguration.uhr();
        HochzeitsZiel ziel = konfiguration.hochzeitsZiel(new HochzeitsKonfiguration.Eigenschaften(HOCHZEIT), uhr);

        assertThat(uhr.getZone()).isEqualTo(HochzeitsZiel.ZONE);
        assertThat(ziel.zeitpunktIso()).isEqualTo("2027-08-07T00:00+02:00");
    }
}
