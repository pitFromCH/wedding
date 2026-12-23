package ch.janaclaudio.hochzeit.zugang.service;

import ch.janaclaudio.hochzeit.versand.service.LinkErzeuger;
import ch.janaclaudio.hochzeit.versand.service.LinkNichtMoeglichException;
import ch.janaclaudio.hochzeit.versand.service.LinkRegel;
import ch.janaclaudio.hochzeit.versand.service.NeuerLink;
import ch.janaclaudio.hochzeit.zugang.repository.Konto;
import ch.janaclaudio.hochzeit.zugang.repository.KontoRepository;
import ch.janaclaudio.hochzeit.zugang.repository.MagicLink;
import ch.janaclaudio.hochzeit.zugang.repository.MagicLinkRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Erzeugt Magic Links fuer {@code versand} ({@link LinkErzeuger}): 256 Bit Zufall (Base64url,
 * 43 Zeichen), gespeichert nur als SHA-256-Hash, {@value #GUELTIG_TAGE} Tage gueltig, einmal
 * verwendbar; ein neuer Link macht alle aelteren des Kontos ungueltig. Laeuft in der Transaktion
 * des Versands: scheitert SMTP, gibt es kein neues Token und die alten Links bleiben gueltig. Ohne
 * {@code @PreAuthorize}, weil auch der Scheduler versendet. Logs ohne Token und Adresse.
 */
@Service
class MagicLinks implements LinkErzeuger {

    private static final Logger LOG = LoggerFactory.getLogger(MagicLinks.class);

    static final int GUELTIG_TAGE = 14;
    static final Duration GUELTIGKEIT = Duration.ofDays(GUELTIG_TAGE);
    private static final int TOKEN_BYTES = 32;

    private final SecureRandom zufall = new SecureRandom();
    private final KontoRepository konten;
    private final MagicLinkRepository links;
    private final Clock uhr;

    MagicLinks(KontoRepository konten, MagicLinkRepository links, Clock uhr) {
        this.konten = konten;
        this.links = links;
        this.uhr = uhr;
    }

    @Override
    @Transactional
    public NeuerLink erzeuge(long kontoId, LinkRegel regel) {
        Konto konto = konten.findById(kontoId).orElseThrow(() -> new LinkNichtMoeglichException(
                LinkNichtMoeglichException.UNBEKANNT));
        if (konto.isGesperrt()) {
            throw new LinkNichtMoeglichException(LinkNichtMoeglichException.GESPERRT);
        }
        if (regel.art() != LinkRegel.Art.PASSWORT_VERGESSEN && konto.getPasswortHash() != null) {
            throw new LinkNichtMoeglichException(LinkNichtMoeglichException.PASSWORT_GESETZT);
        }
        boolean erster = !links.existsByKontoId(kontoId);
        if (regel.art() == LinkRegel.Art.ERSTER_LINK && !erster) {
            throw new LinkNichtMoeglichException(LinkNichtMoeglichException.SCHON_EINGELADEN);
        }
        if (regel.art() == LinkRegel.Art.KEIN_NEUERER_LINK
                && links.existsByKontoIdAndIdGreaterThan(kontoId, regel.letzterLink())) {
            throw new LinkNichtMoeglichException(LinkNichtMoeglichException.NEUERER_LINK);
        }
        String email = konto.getEmail();
        int ersetzt = links.machUngueltig(kontoId);
        byte[] roh = new byte[TOKEN_BYTES];
        zufall.nextBytes(roh);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(roh);
        Instant jetzt = uhr.instant();
        Instant gueltigBis = jetzt.plus(GUELTIGKEIT);
        links.save(new MagicLink(kontoId, hash(token), jetzt, gueltigBis));
        LOG.info("Neuer Link fuer Konto {} ({} aeltere ungueltig)", kontoId, ersetzt);
        return new NeuerLink(token, gueltigBis, email, konto.getSprache(), erster);
    }

    @Override
    @Transactional(readOnly = true)
    public long letzterLink() {
        return links.letzteId().orElse(0L);
    }

    /** SHA-256 des Tokens als Kleinbuchstaben-Hex (64 Zeichen). */
    static String hash(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 fehlt", e);
        }
    }
}
