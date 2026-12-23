package ch.janaclaudio.hochzeit.versand.web;

import ch.janaclaudio.hochzeit.versand.service.Fehlergrund;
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
        boolean fertig = !f.laeuft();
        boolean pause = f.zustand() == Zustand.PAUSE;
        String etappe = text("etappe", locale, f.etappe(), f.etappen().size());
        String haupt = fertig
                ? text(f.zustand() == Zustand.ABGEBROCHEN ? "abgebrochen" : "fertig", locale,
                        f.gesendet(), f.anzahl(), f.fehlgeschlagen())
                : text("gesendet", locale, f.gesendet(), f.anzahl());
        String fehler = fertig || f.fehlgeschlagen() == 0 ? "" : text("fehlgeschlagen", locale, f.fehlgeschlagen());
        String status = switch (f.zustand()) {
            case LAEUFT -> text("laeuft", locale);
            case KONTINGENT -> text("kontingent", locale, f.tageskontingent());
            case WIRD_ABGEBROCHEN -> text("wird-abgebrochen", locale);
            case PAUSE, FERTIG, ABGEBROCHEN -> "";
        };
        long rest = aufgerundeteSekunden(f.restPause());
        String ansage = fertig ? haupt : text("ansage", locale, etappe, haupt,
                f.zustand() == Zustand.KONTINGENT || f.zustand() == Zustand.WIRD_ABGEBROCHEN ? status : fehler)
                .strip();
        return new FortschrittAntwort(f.laufId(), f.typ(), f.laeuft(), etappe, haupt, fehler, status,
                pause ? pausenText(rest, locale) : "", pause ? rest : null, f.verarbeitet(), f.anzahl(),
                kacheln(f.etappen(), locale), ansage, f.abbrechbar(),
                f.offeneEmpfaenger() == 0 ? "" : text("offene", locale, f.offeneEmpfaenger()), offenePfad(f),
                f.fehlgeschlagen() == 0 ? "" : text("fehlerliste", locale, f.fehlgeschlagen()),
                f.fehler().stream().map(e -> fehler(e, locale)).toList());
    }

    /** Vorschau, in der „An die offenen n Empfaenger senden“ weitergeht. */
    private static String offenePfad(Fortschritt f) {
        return switch (f.typ()) {
            case "EINLADUNG" -> "/admin/gaeste/einladungen";
            case "NEUE_LINKS" -> "/admin/gaeste/neue-links?lauf=" + f.laufId();
            default -> throw new IllegalStateException("Keine Vorschau fuer Laeufe " + f.typ());
        };
    }

    private FortschrittAntwort.Fehler fehler(Fortschritt.Fehler e, Locale locale) {
        if (e.gast() == null) {
            return new FortschrittAntwort.Fehler(e.auftragId(), null, text("geloescht", locale), "",
                    grund(e.grund(), locale), false);
        }
        return new FortschrittAntwort.Fehler(e.auftragId(), e.gast().haushaltId(), e.gast().anzeigename(),
                e.gast().email(), grund(e.grund(), locale), e.erneutMoeglich());
    }

    /** Grund in verstaendlichem Deutsch, nie der Text des Mailservers. */
    String grund(Fehlergrund grund, Locale locale) {
        return text("grund." + grund.name(), locale);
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
