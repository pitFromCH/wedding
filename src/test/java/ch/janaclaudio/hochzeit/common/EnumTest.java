package ch.janaclaudio.hochzeit.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import org.junit.jupiter.api.Test;

class EnumTest {

    @Test
    void rolleHatFesteWerteInFesterReihenfolge() {
        assertThat(Rolle.values()).containsExactly(
                Rolle.ADMINISTRATOR, Rolle.APERO, Rolle.HOCHZEIT, Rolle.FERIEN, Rolle.WUNSCHLISTE);
    }

    @Test
    void anlassHatFesteWerteInFesterReihenfolge() {
        assertThat(Anlass.values()).containsExactly(Anlass.APERO, Anlass.HOCHZEIT, Anlass.FERIEN);
    }

    @Test
    void anlassBildetAufGleichnamigeRolleAb() {
        for (Anlass anlass : Anlass.values()) {
            assertThat(anlass.rolle().name()).isEqualTo(anlass.name());
        }
    }

    @Test
    void bereicheMitRolleUndPfadInFesterReihenfolge() {
        assertThat(Bereich.values()).extracting(Bereich::rolle, Bereich::pfad).containsExactly(
                tuple(Rolle.APERO, "apero"),
                tuple(Rolle.HOCHZEIT, "hochzeit"),
                tuple(Rolle.FERIEN, "ferien"),
                tuple(Rolle.WUNSCHLISTE, "wunschliste"));
        assertThat(Bereich.vonPfad("ferien")).contains(Bereich.FERIEN);
        assertThat(Bereich.vonPfad("FERIEN")).isEmpty();
        assertThat(Bereich.vonPfad("irgendwas")).isEmpty();
    }

    @Test
    void namenSindPersistenzstabil() {
        assertThat(Rolle.valueOf("ADMINISTRATOR")).isSameAs(Rolle.ADMINISTRATOR);
        assertThat(Anlass.valueOf("FERIEN").rolle()).isSameAs(Rolle.FERIEN);
    }
}
