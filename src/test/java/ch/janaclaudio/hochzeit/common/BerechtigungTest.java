package ch.janaclaudio.hochzeit.common;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;

/** Zentrale Pruefung der Bereiche mit der echten Rollen-Hierarchie. */
class BerechtigungTest {

    private final Berechtigung berechtigung = new Berechtigung(SicherheitsKonfiguration.rollenHierarchie());

    @AfterEach
    void abmelden() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void jedeRolleOeffnetNurIhrenBereich() {
        for (Bereich bereich : Bereich.values()) {
            anmelden(bereich.rolle());
            assertThat(berechtigung.sichtbareBereiche()).containsExactly(bereich);
        }
    }

    @Test
    void mehrereRollenInFesterReihenfolge() {
        anmelden(Rolle.WUNSCHLISTE, Rolle.APERO);
        assertThat(berechtigung.sichtbareBereiche()).containsExactly(Bereich.APERO, Bereich.WUNSCHLISTE);
        assertThat(berechtigung.darf(Bereich.HOCHZEIT)).isFalse();
    }

    @Test
    void adminSiehtAlleBereiche() {
        anmelden(Rolle.ADMINISTRATOR);
        assertThat(berechtigung.sichtbareBereiche()).containsExactly(Bereich.values());
    }

    @Test
    void ohneRolleAnonymOderOhneAnmeldungNichts() {
        anmelden();
        assertThat(berechtigung.sichtbareBereiche()).isEmpty();

        setze(new AnonymousAuthenticationToken("k", "anonym", AuthorityUtils.createAuthorityList("ROLE_ANONYMOUS")));
        assertThat(berechtigung.sichtbareBereiche()).isEmpty();

        setze(UsernamePasswordAuthenticationToken.unauthenticated("gast@example.ch", "x"));
        assertThat(berechtigung.sichtbareBereiche()).isEmpty();

        SecurityContextHolder.clearContext();
        assertThat(berechtigung.sichtbareBereiche()).isEmpty();
    }

    @Test
    void anlassNurMitAnlassRolleOderAlsAdmin() {
        for (Rolle rolle : Rolle.values()) {
            anmelden(rolle);
            assertThat(berechtigung.hatAnlass()).as(rolle.name()).isEqualTo(rolle != Rolle.WUNSCHLISTE);
        }
        anmelden(Rolle.WUNSCHLISTE, Rolle.FERIEN);
        assertThat(berechtigung.hatAnlass()).isTrue();
        anmelden();
        assertThat(berechtigung.hatAnlass()).isFalse();
        SecurityContextHolder.clearContext();
        assertThat(berechtigung.hatAnlass()).isFalse();
    }

    @Test
    void eigeneAnlaesseInFesterReihenfolge() {
        anmelden(Rolle.FERIEN, Rolle.WUNSCHLISTE, Rolle.APERO);
        assertThat(berechtigung.anlaesse()).containsExactly(Anlass.APERO, Anlass.FERIEN);
        anmelden(Rolle.ADMINISTRATOR);
        assertThat(berechtigung.anlaesse()).containsExactly(Anlass.values());
        anmelden(Rolle.WUNSCHLISTE);
        assertThat(berechtigung.anlaesse()).isEmpty();
        SecurityContextHolder.clearContext();
        assertThat(berechtigung.anlaesse()).isEmpty();
    }

    @Test
    void unbekannterBereichIstNieErlaubt() {
        anmelden(Rolle.ADMINISTRATOR);
        assertThat(berechtigung.darf(null)).isFalse();
    }

    private static void anmelden(Rolle... rollen) {
        setze(UsernamePasswordAuthenticationToken.authenticated("gast@example.ch", null,
                AuthorityUtils.createAuthorityList(
                        Arrays.stream(rollen).map(r -> "ROLE_" + r.name()).toArray(String[]::new))));
    }

    private static void setze(Authentication anmeldung) {
        SecurityContextHolder.getContext().setAuthentication(anmeldung);
    }
}
