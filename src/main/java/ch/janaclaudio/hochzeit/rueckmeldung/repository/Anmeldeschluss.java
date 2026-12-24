package ch.janaclaudio.hochzeit.rueckmeldung.repository;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.Objects;

/**
 * Anmeldeschluss (Bereich rueckmeldung) fuer alle Anlaesse: genau eine Zeile, angelegt von der Migration V9.
 */
@Entity
@Table(name = "anmeldeschluss")
public class Anmeldeschluss {

    /** ID der einzigen Zeile. */
    public static final long ID = 1L;

    @Id
    private Long id;

    @Column(name = "ende")
    private Instant ende;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    protected Anmeldeschluss() {
        // fuer JPA
    }

    /** Ein gesetzter Anmeldeschluss laesst sich aendern, aber nicht entfernen. */
    public void aendereEnde(Instant neuesEnde) {
        this.ende = Objects.requireNonNull(neuesEnde, "ende");
    }

    /** Exklusives Ende der Frist, {@code null} solange nicht gesetzt. */
    public Instant getEnde() {
        return ende;
    }

    public long getVersion() {
        return version;
    }
}
