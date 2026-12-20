package ch.janaclaudio.hochzeit.gaeste.web;

import ch.janaclaudio.hochzeit.gaeste.service.GaesteFilter;
import ch.janaclaudio.hochzeit.gaeste.service.Richtung;
import ch.janaclaudio.hochzeit.gaeste.service.Sortierung;
import java.util.Map;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * Links der Gaeste-Liste (kontextrelativ, fuer {@code @{...}}): Tabs behalten Suche und
 * Sortierung, Spaltenkoepfe behalten Filter und Suche. Standardwerte entfallen in der URL.
 */
public record ListenLinks(GaesteFilter filter, String suche, Sortierung sortierung, Richtung richtung) {

    static final String PFAD = "/admin/gaeste";

    /** Link auf den Tab {@code ziel}. */
    public String filter(GaesteFilter ziel) {
        return link(ziel, suche, sortierung, richtung);
    }

    /** Link des Spaltenkopfs: aktive Spalte kehrt die Richtung um, andere sortieren aufsteigend. */
    public String sortierung(Sortierung spalte) {
        Richtung neu = spalte == sortierung ? richtung.umgekehrt() : Richtung.AUF;
        return link(filter, suche, spalte, neu);
    }

    /** {@code aria-sort} der Spalte, {@code null} fuer nicht sortierte Spalten. */
    public String ariaSort(Sortierung spalte) {
        if (spalte != sortierung) {
            return null;
        }
        return richtung == Richtung.AUF ? "ascending" : "descending";
    }

    private static String link(GaesteFilter filter, String suche, Sortierung sortierung, Richtung richtung) {
        UriComponentsBuilder url = UriComponentsBuilder.fromPath(PFAD);
        if (filter != GaesteFilter.ALLE) {
            url.queryParam("filter", filter.parameter());
        }
        boolean mitSuche = suche != null && !suche.isEmpty();
        if (mitSuche) {
            // Als Template-Variable, damit auch "+" und "&" kodiert werden (sonst wird "+" zum Leerzeichen).
            url.queryParam("q", "{q}");
        }
        if (sortierung != Sortierung.HAUSHALT || richtung != Richtung.AUF) {
            url.queryParam("sort", sortierung.parameter());
            url.queryParam("richtung", richtung.parameter());
        }
        return url.encode().buildAndExpand(mitSuche ? Map.of("q", suche) : Map.of()).toUriString();
    }
}
