package ch.janaclaudio.hochzeit.zugang.service;

import ch.janaclaudio.hochzeit.common.LoginWartezeitException;
import ch.janaclaudio.hochzeit.zugang.repository.LoginStand;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Form-Login mit Fehlversuchszaehler: Wartezeit und Sperre werden vor und nach dem Passwortvergleich
 * geprueft ({@link LoginVersuche}). Der Vergleich selbst (samt gleicher Dauer bei unbekannter Adresse)
 * bleibt bei {@link DaoAuthenticationProvider} und laeuft ausserhalb jeder Transaktion. Wartezeit meldet
 * {@link LoginWartezeitException}, Sperre {@link LockedException}, alles andere
 * {@link BadCredentialsException}.
 */
@Component
class LoginPruefung implements AuthenticationProvider {

    private final DaoAuthenticationProvider passwortVergleich;
    private final LoginVersuche versuche;

    LoginPruefung(KontoDetailsService konten, PasswordEncoder passwortEncoder, LoginVersuche versuche) {
        this.passwortVergleich = new DaoAuthenticationProvider(konten);
        this.passwortVergleich.setPasswordEncoder(passwortEncoder);
        this.versuche = versuche;
    }

    @Override
    public Authentication authenticate(Authentication anfrage) {
        String email = anfrage.getName();
        ablehnenAusserOffen(versuche.stand(email));
        Authentication angemeldet;
        try {
            angemeldet = passwortVergleich.authenticate(anfrage);
        } catch (BadCredentialsException e) {
            ablehnenAusserOffen(versuche.fehlversuch(email));
            throw e;
        }
        ablehnenAusserOffen(versuche.erfolg(email)
                .orElseThrow(() -> new BadCredentialsException("Konto nicht mehr vorhanden")));
        return angemeldet;
    }

    @Override
    public boolean supports(Class<?> typ) {
        return passwortVergleich.supports(typ);
    }

    private static void ablehnenAusserOffen(LoginStand stand) {
        switch (stand) {
            case OFFEN -> { }
            case WARTEZEIT -> throw new LoginWartezeitException();
            case GESPERRT -> throw new LockedException("Konto gesperrt");
        }
    }
}
