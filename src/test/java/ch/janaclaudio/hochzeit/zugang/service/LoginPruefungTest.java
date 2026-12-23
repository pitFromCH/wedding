package ch.janaclaudio.hochzeit.zugang.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ch.janaclaudio.hochzeit.common.LoginWartezeitException;
import ch.janaclaudio.hochzeit.zugang.repository.LoginStand;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;

/** Ablauf der {@link LoginPruefung}, wenn sich der Stand waehrend des Passwortvergleichs aendert (Story 3.4). */
class LoginPruefungTest {

    private static final String EMAIL = "anna@x.ch";
    private static final String PASSWORT = "Sonnenblume-42";

    private final KontoDetailsService konten = mock(KontoDetailsService.class);
    private final LoginVersuche versuche = mock(LoginVersuche.class);
    private final LoginPruefung pruefung = new LoginPruefung(konten,
            PasswordEncoderFactories.createDelegatingPasswordEncoder(), versuche);

    @BeforeEach
    void offenesKonto() {
        when(konten.loadUserByUsername(anyString()))
                .thenAnswer(a -> User.withUsername(EMAIL).password("{noop}" + PASSWORT).roles("HOCHZEIT").build());
        when(versuche.stand(EMAIL)).thenReturn(LoginStand.OFFEN);
    }

    @Test
    void richtigesPasswortNachBeginnVonWartezeitOderSperreWirdAbgelehnt() {
        when(versuche.erfolg(EMAIL)).thenReturn(Optional.of(LoginStand.WARTEZEIT));
        assertThatThrownBy(() -> pruefung.authenticate(anfrage(PASSWORT))).isInstanceOf(LoginWartezeitException.class);

        when(versuche.erfolg(EMAIL)).thenReturn(Optional.of(LoginStand.GESPERRT));
        assertThatThrownBy(() -> pruefung.authenticate(anfrage(PASSWORT))).isInstanceOf(LockedException.class);

        when(versuche.erfolg(EMAIL)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> pruefung.authenticate(anfrage(PASSWORT))).isInstanceOf(BadCredentialsException.class);

        when(versuche.erfolg(EMAIL)).thenReturn(Optional.of(LoginStand.OFFEN));
        assertThat(pruefung.authenticate(anfrage(PASSWORT)).isAuthenticated()).isTrue();
        verify(versuche, never()).fehlversuch(anyString());
    }

    @Test
    void inWartezeitOderSperreWirdDasPasswortNichtVerglichen() {
        when(versuche.stand(EMAIL)).thenReturn(LoginStand.WARTEZEIT);
        assertThatThrownBy(() -> pruefung.authenticate(anfrage(PASSWORT))).isInstanceOf(LoginWartezeitException.class);
        when(versuche.stand(EMAIL)).thenReturn(LoginStand.GESPERRT);
        assertThatThrownBy(() -> pruefung.authenticate(anfrage(PASSWORT))).isInstanceOf(LockedException.class);

        verify(konten, never()).loadUserByUsername(anyString());
        verify(versuche, never()).fehlversuch(anyString());
        verify(versuche, never()).erfolg(anyString());
    }

    private static Authentication anfrage(String passwort) {
        return UsernamePasswordAuthenticationToken.unauthenticated(EMAIL, passwort);
    }
}
