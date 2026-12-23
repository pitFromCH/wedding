package ch.janaclaudio.hochzeit.versand.service;

import ch.janaclaudio.hochzeit.common.Sprache;
import java.time.Instant;
import java.util.Objects;

/**
 * Ergebnis von {@link LinkErzeuger#erzeuge(long, LinkRegel)}. Das Token steht nur hier im Klartext und wird
 * nie gespeichert oder geloggt ({@link #toString()} verbirgt Token und Adresse).
 *
 * @param token Klartext-Token fuer den Link
 * @param gueltigBis Ablaufzeitpunkt (UTC)
 * @param email aktuelle Adresse des Kontos
 * @param sprache Profilsprache des Kontos (Sprache der Mail)
 * @param erster ob das Konto vorher noch nie einen Link bekam
 */
public record NeuerLink(String token, Instant gueltigBis, String email, Sprache sprache, boolean erster) {

    public NeuerLink {
        Objects.requireNonNull(token, "token");
        Objects.requireNonNull(gueltigBis, "gueltigBis");
        Objects.requireNonNull(email, "email");
        Objects.requireNonNull(sprache, "sprache");
    }

    @Override
    public String toString() {
        return "NeuerLink[token=***, gueltigBis=" + gueltigBis + ", email=***, sprache=" + sprache
                + ", erster=" + erster + "]";
    }
}
