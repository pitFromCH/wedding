package ch.janaclaudio.hochzeit.zugang.repository;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.SequenceGenerator;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.Objects;

/**
 * Persoenlicher Link eines Kontos (Bereich zugang). Gespeichert wird nur der SHA-256-Hash des
 * Tokens (hex), nie das Token. Einmal verwendbar ({@code eingeloestAm}), befristet
 * ({@code gueltigBis}) und durch einen neueren Link ersetzbar ({@code ungueltig}).
 */
@Entity
@Table(name = "magic_link")
public class MagicLink {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "magic_link_seq")
    @SequenceGenerator(name = "magic_link_seq", sequenceName = "magic_link_seq", allocationSize = 1)
    private Long id;

    @Column(name = "konto_id", nullable = false, updatable = false)
    private Long kontoId;

    @Column(name = "token_hash", nullable = false, unique = true, length = 64, updatable = false)
    private String tokenHash;

    @Column(name = "erstellt_am", nullable = false, updatable = false)
    private Instant erstelltAm;

    @Column(name = "gueltig_bis", nullable = false, updatable = false)
    private Instant gueltigBis;

    @Column(name = "eingeloest_am")
    private Instant eingeloestAm;

    @Column(name = "ungueltig", nullable = false)
    private boolean ungueltig;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    protected MagicLink() {
        // fuer JPA
    }

    public MagicLink(long kontoId, String tokenHash, Instant erstelltAm, Instant gueltigBis) {
        this.kontoId = kontoId;
        this.tokenHash = Objects.requireNonNull(tokenHash, "tokenHash");
        this.erstelltAm = Objects.requireNonNull(erstelltAm, "erstelltAm");
        this.gueltigBis = Objects.requireNonNull(gueltigBis, "gueltigBis");
    }

    /** Ob der Link zum Zeitpunkt noch eingeloest werden kann. */
    public boolean verwendbar(Instant jetzt) {
        return !ungueltig && eingeloestAm == null && jetzt.isBefore(gueltigBis);
    }

    public Long getId() {
        return id;
    }

    public long getKontoId() {
        return kontoId;
    }

    public String getTokenHash() {
        return tokenHash;
    }

    public Instant getErstelltAm() {
        return erstelltAm;
    }

    public Instant getGueltigBis() {
        return gueltigBis;
    }

    public Instant getEingeloestAm() {
        return eingeloestAm;
    }

    public boolean isUngueltig() {
        return ungueltig;
    }
}
