package ch.janaclaudio.hochzeit.gaeste.web;

import ch.janaclaudio.hochzeit.common.Sprache;
import ch.janaclaudio.hochzeit.gaeste.service.GaesteFilter;
import ch.janaclaudio.hochzeit.gaeste.service.SammelAuswahl;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * Adressen (kontextrelativ, fuer {@code @{...}}) und Texte eines Sammelversands. Eine Auswahl „Nachsenden“ bleibt
 * ueber {@code ?lauf=} in allen Adressen erhalten.
 */
public record SammelLinks(SammelAuswahl auswahl) {

    static final String EINLADUNGEN = ListenLinks.PFAD + "/einladungen";
    static final String NEUE_LINKS = ListenLinks.PFAD + "/neue-links";

    /** Anfang der Message-Keys, die je Art verschieden sind. */
    public String texte() {
        return switch (auswahl.art()) {
            case EINLADUNG -> "admin.einladungen";
            case NEUE_LINKS -> "admin.neue-links";
        };
    }

    public String vorschau() {
        return adresse(pfad()).toUriString();
    }

    public String vorschau(Sprache sprache) {
        return adresse(pfad()).queryParam("sprache", sprache.code()).toUriString();
    }

    public String bestaetigung(String stand) {
        return adresse(pfad() + "/senden").queryParam("stand", stand).toUriString();
    }

    /** Ziel des Testmail-Formulars; die Auswahl steht im Formular. */
    public String testmail() {
        return pfad() + "/testmail";
    }

    /** Ziel des Startformulars; die Auswahl steht im Formular. */
    public String senden() {
        return pfad() + "/senden";
    }

    /** Die Gaeste-Liste, bei neuen Links im Tab, aus dem man kommt. */
    public String liste() {
        return switch (auswahl.art()) {
            case EINLADUNG -> ListenLinks.PFAD;
            case NEUE_LINKS -> ListenLinks.PFAD + "?filter=" + GaesteFilter.LINK_OFFEN.parameter();
        };
    }

    private String pfad() {
        return switch (auswahl.art()) {
            case EINLADUNG -> EINLADUNGEN;
            case NEUE_LINKS -> NEUE_LINKS;
        };
    }

    private UriComponentsBuilder adresse(String pfad) {
        UriComponentsBuilder url = UriComponentsBuilder.fromPath(pfad);
        return auswahl.nachLauf() == null ? url : url.queryParam("lauf", auswahl.nachLauf());
    }
}
