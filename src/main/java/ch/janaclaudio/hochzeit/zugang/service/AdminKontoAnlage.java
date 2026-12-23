package ch.janaclaudio.hochzeit.zugang.service;

import ch.janaclaudio.hochzeit.common.Rolle;
import ch.janaclaudio.hochzeit.common.Sprache;
import ch.janaclaudio.hochzeit.zugang.repository.Konto;
import ch.janaclaudio.hochzeit.zugang.repository.KontoRepository;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.EnumSet;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * Legt beim Start das Admin-Konto aus {@code ADMIN_EMAIL}/{@code ADMIN_PASSWORT} an, wenn es
 * noch kein Konto mit dieser E-Mail gibt. Ein bestehendes Konto bleibt unveraendert (auch bei
 * geaendertem Passwort). Beide Werte leer: Start ohne Admin-Konto mit Warnung; nur einer
 * gesetzt: Start bricht ab. Logs und Meldungen enthalten nie E-Mail oder Passwort.
 */
@Component
@EnableConfigurationProperties(AdminKontoAnlage.Eigenschaften.class)
public class AdminKontoAnlage implements ApplicationRunner {

    private static final Logger LOG = LoggerFactory.getLogger(AdminKontoAnlage.class);

    /** BCrypt verarbeitet hoechstens 72 Bytes. */
    static final int MAX_PASSWORT_BYTES = 72;

    /** Werte unter {@code zugang.admin.*}; {@link #toString()} ohne Inhalte. */
    @ConfigurationProperties("zugang.admin")
    public record Eigenschaften(String email, String passwort) {

        /** Ob die (normalisierte) E-Mail die des Admin-Kontos aus der Konfiguration ist. */
        boolean istAdminKonto(String kontoEmail) {
            String adminEmail = Konto.normalisiereEmail(email);
            return StringUtils.hasText(adminEmail) && adminEmail.equals(kontoEmail);
        }

        @Override
        public String toString() {
            return "Eigenschaften[email=***, passwort=***]";
        }
    }

    private final Eigenschaften eigenschaften;
    private final KontoRepository konten;
    private final PasswordEncoder passwortEncoder;
    private final Clock uhr;

    AdminKontoAnlage(Eigenschaften eigenschaften, KontoRepository konten, PasswordEncoder passwortEncoder,
            Clock uhr) {
        this.eigenschaften = eigenschaften;
        this.konten = konten;
        this.passwortEncoder = passwortEncoder;
        this.uhr = uhr;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        String email = Konto.normalisiereEmail(eigenschaften.email());
        String passwort = eigenschaften.passwort();
        boolean mitEmail = StringUtils.hasText(email);
        boolean mitPasswort = StringUtils.hasText(passwort);

        if (!mitEmail && !mitPasswort) {
            LOG.warn("ADMIN_EMAIL und ADMIN_PASSWORT sind nicht gesetzt: kein Admin-Konto angelegt");
            return;
        }
        if (mitEmail != mitPasswort) {
            throw new IllegalStateException(
                    "ADMIN_EMAIL und ADMIN_PASSWORT muessen beide gesetzt oder beide leer sein");
        }
        if (konten.findByEmail(email).isPresent()) {
            LOG.info("Admin-Konto existiert bereits, unveraendert");
            return;
        }
        if (passwort.getBytes(StandardCharsets.UTF_8).length > MAX_PASSWORT_BYTES) {
            throw new IllegalStateException("ADMIN_PASSWORT ist laenger als " + MAX_PASSWORT_BYTES + " Bytes");
        }
        konten.save(new Konto(email, passwortEncoder.encode(passwort), EnumSet.of(Rolle.ADMINISTRATOR),
                Sprache.DE, uhr.instant()));
        LOG.info("Admin-Konto angelegt");
    }
}
