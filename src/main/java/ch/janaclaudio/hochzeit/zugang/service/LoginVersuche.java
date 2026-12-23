package ch.janaclaudio.hochzeit.zugang.service;

import ch.janaclaudio.hochzeit.zugang.repository.Konto;
import ch.janaclaudio.hochzeit.zugang.repository.KontoRepository;
import ch.janaclaudio.hochzeit.zugang.repository.LoginStand;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * Zaehlt Fehlversuche beim Login am Konto (Story 3.4, Regeln in {@link Konto#fehlversuch}). Laeuft vor der
 * Anmeldung, deshalb ohne {@code @PreAuthorize}. {@link #fehlversuch} und {@link #erfolg} lesen das Konto
 * mit Datenbank-Sperre: parallele Versuche zaehlen einzeln, und wer erst nach Beginn von Wartezeit oder
 * Sperre fertig geprueft ist, wird abgelehnt. Unbekannte Adressen und nicht gesperrte Konten ohne Passwort
 * zaehlen nie. Logs enthalten nur die Konto-ID.
 */
@Service
public class LoginVersuche {

    private static final Logger LOG = LoggerFactory.getLogger(LoginVersuche.class);

    private final KontoRepository konten;
    private final Sitzungen sitzungen;
    private final Clock uhr;
    private final AdminKontoAnlage.Eigenschaften admin;

    LoginVersuche(KontoRepository konten, Sitzungen sitzungen, Clock uhr, AdminKontoAnlage.Eigenschaften admin) {
        this.konten = konten;
        this.sitzungen = sitzungen;
        this.uhr = uhr;
        this.admin = admin;
    }

    /** Stand vor dem Passwortvergleich; unbekannte Adressen gelten als {@code OFFEN}. */
    @Transactional(readOnly = true)
    public LoginStand stand(String email) {
        return konten.findByEmail(normalisiert(email))
                .map(konto -> konto.loginStand(uhr.instant()))
                .orElse(LoginStand.OFFEN);
    }

    /**
     * Zaehlt einen Fehlversuch, ausser waehrend Wartezeit oder Sperre. Beginnt damit die Sperre, enden nach
     * dem Commit alle Sessions des Kontos.
     *
     * @return Stand danach; {@code OFFEN} heisst allgemeine Meldung
     */
    @Transactional
    public LoginStand fehlversuch(String email) {
        Optional<Konto> gefunden = konten.findeMitSperre(normalisiert(email));
        if (gefunden.isEmpty()) {
            return LoginStand.OFFEN;
        }
        Konto konto = gefunden.get();
        // Zeit erst nach dem Warten auf die Datenbank-Sperre lesen.
        Instant jetzt = uhr.instant();
        LoginStand vorher = konto.loginStand(jetzt);
        if (vorher != LoginStand.OFFEN || !StringUtils.hasText(konto.getPasswortHash())) {
            return vorher;
        }
        LoginStand danach = konto.fehlversuch(jetzt, !admin.istAdminKonto(konto.getEmail()));
        if (danach == LoginStand.WARTEZEIT) {
            LOG.info("Konto {}: Wartezeit nach {} Fehlversuchen", konto.getId(), konto.getFehlversuche());
        } else if (danach == LoginStand.GESPERRT) {
            sitzungen.beendenNachCommit(konto.getEmail());
            LOG.warn("Konto {} nach {} Fehlversuchen gesperrt, Sessions werden beendet", konto.getId(),
                    konto.getFehlversuche());
        }
        return danach;
    }

    /**
     * Richtiges Passwort: setzt Zaehler und Wartezeit zurueck, wenn der Login noch erlaubt ist.
     *
     * @return Stand; nur bei {@code OFFEN} darf der Login gelingen. Leer, wenn es das Konto nicht mehr gibt
     */
    @Transactional
    public Optional<LoginStand> erfolg(String email) {
        return konten.findeMitSperre(normalisiert(email)).map(konto -> {
            LoginStand stand = konto.loginStand(uhr.instant());
            if (stand == LoginStand.OFFEN) {
                konto.fehlversucheZuruecksetzen();
            }
            return stand;
        });
    }

    private static String normalisiert(String email) {
        return email == null ? "" : Konto.normalisiereEmail(email);
    }
}
