package ch.janaclaudio.hochzeit.zugang.service;

import ch.janaclaudio.hochzeit.zugang.repository.Konto;
import ch.janaclaudio.hochzeit.zugang.repository.KontoRepository;
import ch.janaclaudio.hochzeit.zugang.repository.MagicLink;
import ch.janaclaudio.hochzeit.zugang.repository.MagicLinkRepository;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.CredentialsContainer;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Passwort ueber einen Magic Link setzen (Story 3.2) oder nach „Passwort vergessen“ ersetzen (Story
 * 3.5). Oeffentlich aufrufbar, deshalb ohne {@code @PreAuthorize}: wer das Token kennt, darf genau
 * dieses Konto einmal mit einem Passwort versehen. Der Link wird per SHA-256-Hash gesucht
 * ({@link MagicLinks#hash}); gueltig heisst nicht ungueltig, nicht eingeloest und {@code gueltig_bis}
 * in der Zukunft. Ein gesperrtes Konto kann kein Passwort setzen. Das neue Passwort setzt Fehlversuche
 * und Wartezeit zurueck und beendet nach dem Commit alle Sessions des Kontos; der Aufrufer meldet erst
 * danach an. Logs enthalten nur die Konto-ID, nie Token, Adresse oder Passwort.
 */
@Service
public class LinkEinloesung {

    private static final Logger LOG = LoggerFactory.getLogger(LinkEinloesung.class);

    static final int MIN_ZEICHEN = 10;
    static final int MAX_BYTES = 72;
    /** Echte Tokens haben 43 Zeichen; laengere werden gar nicht erst gehasht. */
    private static final int MAX_TOKEN_LAENGE = 128;

    private final KontoRepository konten;
    private final MagicLinkRepository links;
    private final Sitzungen sitzungen;
    private final PasswordEncoder passwortEncoder;
    private final Clock uhr;

    LinkEinloesung(KontoRepository konten, MagicLinkRepository links, Sitzungen sitzungen,
            PasswordEncoder passwortEncoder, Clock uhr) {
        this.konten = konten;
        this.links = links;
        this.sitzungen = sitzungen;
        this.passwortEncoder = passwortEncoder;
        this.uhr = uhr;
    }

    /** Zustand des Links: {@code GUELTIG}, {@code UNGUELTIG} oder {@code GESPERRT}, mit Profilsprache. */
    @Transactional(readOnly = true)
    public Einloesung pruefe(String token) {
        Instant jetzt = uhr.instant();
        Optional<Treffer> treffer = finde(token, jetzt, konten::findById);
        if (treffer.isEmpty()) {
            return Einloesung.UNGUELTIG;
        }
        Konto konto = treffer.get().konto();
        Einloesung.Stand stand = konto.isGesperrt() ? Einloesung.Stand.GESPERRT : Einloesung.Stand.GUELTIG;
        return new Einloesung(stand, konto.getSprache(), Set.of(), null);
    }

    /**
     * Prueft Link, Sperre und Passwortregeln; erst wenn alles stimmt, wird der Link bedingt
     * eingeloest, alle uebrigen Links des Kontos werden ungueltig und das Passwort wird gehasht
     * gespeichert, alles in einer Transaktion. Bei jedem Fehler wird nichts gespeichert.
     *
     * <p>Liest das Konto mit Datenbank-Sperre: gleichzeitig gezaehlte Fehlversuche werden sicher
     * zurueckgesetzt, eine gleichzeitige Sperre gilt.
     */
    @Transactional
    public Einloesung einloesen(String token, String passwort, String wiederholung) {
        Instant jetzt = uhr.instant();
        Optional<Treffer> treffer = finde(token, jetzt, konten::findeMitSperre);
        if (treffer.isEmpty()) {
            return Einloesung.UNGUELTIG;
        }
        MagicLink link = treffer.get().link();
        Konto konto = treffer.get().konto();
        if (konto.isGesperrt()) {
            LOG.info("Link fuer gesperrtes Konto {} abgelehnt", konto.getId());
            return new Einloesung(Einloesung.Stand.GESPERRT, konto.getSprache(), Set.of(), null);
        }
        Set<PasswortFehler> fehler = pruefePasswort(passwort, wiederholung);
        if (!fehler.isEmpty()) {
            return new Einloesung(Einloesung.Stand.PASSWORT_UNGUELTIG, konto.getSprache(), fehler, null);
        }
        if (links.loeseEin(link.getId(), jetzt) == 0) {
            // Gleichzeitig eingeloest oder ersetzt: wie ein ungueltiger Link.
            return Einloesung.UNGUELTIG;
        }
        int ersetzt = links.machUngueltigAusser(konto.getId(), link.getId());
        konto.setzePasswort(passwortEncoder.encode(passwort));
        konten.flush();
        sitzungen.beendenNachCommit(konto.getEmail());
        LOG.info("Link eingeloest, Passwort fuer Konto {} gesetzt ({} weitere Links ungueltig)", konto.getId(),
                ersetzt);
        UserDetails benutzer = KontoDetailsService.benutzer(konto);
        if (benutzer instanceof CredentialsContainer mitHash) {
            mitHash.eraseCredentials();
        }
        return new Einloesung(Einloesung.Stand.EINGELOEST, konto.getSprache(), Set.of(), benutzer);
    }

    /** Passwortregeln: mindestens {@value #MIN_ZEICHEN} Zeichen, hoechstens {@value #MAX_BYTES} Bytes, beide gleich. */
    static Set<PasswortFehler> pruefePasswort(String passwort, String wiederholung) {
        Set<PasswortFehler> fehler = EnumSet.noneOf(PasswortFehler.class);
        String wert = passwort == null ? "" : passwort;
        if (wert.codePointCount(0, wert.length()) < MIN_ZEICHEN) {
            fehler.add(PasswortFehler.ZU_KURZ);
        } else if (wert.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES) {
            fehler.add(PasswortFehler.ZU_LANG);
        }
        if (!wert.equals(wiederholung == null ? "" : wiederholung)) {
            fehler.add(PasswortFehler.UNGLEICH);
        }
        return fehler;
    }

    private Optional<Treffer> finde(String token, Instant jetzt,
            Function<Long, Optional<Konto>> kontoSuche) {
        if (token == null || token.isBlank() || token.length() > MAX_TOKEN_LAENGE) {
            return Optional.empty();
        }
        return links.findByTokenHash(MagicLinks.hash(token))
                .filter(link -> link.verwendbar(jetzt))
                .flatMap(link -> kontoSuche.apply(link.getKontoId()).map(konto -> new Treffer(link, konto)));
    }

    private record Treffer(MagicLink link, Konto konto) {
    }
}
