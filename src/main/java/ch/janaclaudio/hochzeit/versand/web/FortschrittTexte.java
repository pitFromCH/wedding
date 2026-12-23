package ch.janaclaudio.hochzeit.versand.web;

import ch.janaclaudio.hochzeit.versand.service.Fortschritt;
import ch.janaclaudio.hochzeit.versand.service.Fortschritt.EtappenZustand;
import ch.janaclaudio.hochzeit.versand.service.Fortschritt.Zustand;
import ch.janaclaudio.hochzeit.versand.web.FortschrittAntwort.Kachel;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.stream.IntStream;
import org.springframework.context.MessageSource;
import org.springframework.stereotype.Component;

/** Uebersetzt den {@link Fortschritt} in die Texte der Fortschrittsseite; Seite und JSON zeigen dasselbe. */
@Component
class FortschrittTexte {

    private final MessageSource texte;

    FortschrittTexte(MessageSource texte) {
        this.texte = texte;
    }

    FortschrittAntwort antwort(Fortschritt f, Locale locale) {
        boolean fertig = f.zustand() == Zustand.FERTIG;
        boolean pause = f.zustand() == Zustand.PAUSE;
        String etappe = text("etappe", locale, f.etappe(), f.etappen().size());
        String haupt = fertig
                ? text("fertig", locale, f.gesendet(), f.anzahl(), f.fehlgeschlagen())
                : text("gesendet", locale, f.gesendet(), f.anzahl());
        String fehler = fertig || f.fehlgeschlagen() == 0 ? "" : text("fehlgeschlagen", locale, f.fehlgeschlagen());
        String status = switch (f.zustand()) {
            case LAEUFT -> text("laeuft", locale);
            case KONTINGENT -> text("kontingent", locale, f.tageskontingent());
            case PAUSE, FERTIG -> "";
        };
        long rest = aufgerundeteSekunden(f.restPause());
        String ansage = fertig ? haupt : text("ansage", locale, etappe, haupt,
                f.zustand() == Zustand.KONTINGENT ? status : fehler).strip();
        return new FortschrittAntwort(f.laufId(), f.typ(), f.laeuft(), etappe, haupt, fehler, status,
                pause ? pausenText(rest, locale) : "", pause ? rest : null, f.verarbeitet(), f.anzahl(),
                kacheln(f.etappen(), locale), ansage);
    }

    private String pausenText(long rest, Locale locale) {
        return rest == 0 ? text("gleich", locale)
                : text("naechste", locale, "%d:%02d".formatted(rest / 60, rest % 60));
    }

    private List<Kachel> kacheln(List<EtappenZustand> etappen, Locale locale) {
        return IntStream.range(0, etappen.size())
                .mapToObj(i -> new Kachel(i + 1, etappen.get(i).name().toLowerCase(Locale.ROOT),
                        text("kachel." + etappen.get(i).name(), locale, i + 1)))
                .toList();
    }

    private static long aufgerundeteSekunden(Duration dauer) {
        return dauer.plusSeconds(1).minusNanos(1).toSeconds();
    }

    private String text(String schluessel, Locale locale, Object... argumente) {
        return texte.getMessage("admin.versand." + schluessel, argumente, locale);
    }
}
