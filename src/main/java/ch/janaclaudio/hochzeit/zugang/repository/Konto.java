package ch.janaclaudio.hochzeit.zugang.repository;

import ch.janaclaudio.hochzeit.common.Rolle;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.SequenceGenerator;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * Konto (Bereich zugang): E-Mail-Adresse, optionaler Passwort-Hash und Rollen. Die E-Mail wird
 * immer normalisiert ({@link #normalisiereEmail(String)}) gespeichert.
 */
@Entity
@Table(name = "konto")
public class Konto {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "konto_seq")
    @SequenceGenerator(name = "konto_seq", sequenceName = "konto_seq", allocationSize = 1)
    private Long id;

    @Column(name = "email", nullable = false, unique = true, length = 254)
    private String email;

    @Column(name = "passwort_hash")
    private String passwortHash;

    @Column(name = "erstellt_am", nullable = false)
    private Instant erstelltAm;

    // Als VARCHAR, nicht als natives ENUM (MariaDB): portabel und ohne Migration erweiterbar.
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "konto_rolle", joinColumns = @JoinColumn(name = "konto_id"))
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "rolle", nullable = false, length = 30)
    private Set<Rolle> rollen = EnumSet.noneOf(Rolle.class);

    protected Konto() {
        // fuer JPA
    }

    public Konto(String email, String passwortHash, Set<Rolle> rollen, Instant erstelltAm) {
        this.email = normalisiereEmail(Objects.requireNonNull(email, "email"));
        this.passwortHash = passwortHash;
        this.rollen = rollen.isEmpty() ? EnumSet.noneOf(Rolle.class) : EnumSet.copyOf(rollen);
        this.erstelltAm = Objects.requireNonNull(erstelltAm, "erstelltAm");
    }

    /** Getrimmt und klein geschrieben (Locale.ROOT); {@code null} bleibt {@code null}. */
    public static String normalisiereEmail(String email) {
        return email == null ? null : email.strip().toLowerCase(Locale.ROOT);
    }

    public Long getId() {
        return id;
    }

    public String getEmail() {
        return email;
    }

    public String getPasswortHash() {
        return passwortHash;
    }

    public Instant getErstelltAm() {
        return erstelltAm;
    }

    public Set<Rolle> getRollen() {
        return Collections.unmodifiableSet(rollen);
    }
}
