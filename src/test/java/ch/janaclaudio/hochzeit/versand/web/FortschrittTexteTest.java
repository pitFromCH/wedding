package ch.janaclaudio.hochzeit.versand.web;

import static org.assertj.core.api.Assertions.assertThat;

import ch.janaclaudio.hochzeit.gaeste.service.LinkErgebnis;
import ch.janaclaudio.hochzeit.versand.repository.LaufTyp;
import ch.janaclaudio.hochzeit.versand.service.AbbruchErgebnis;
import ch.janaclaudio.hochzeit.versand.service.ErneutErgebnis;
import ch.janaclaudio.hochzeit.versand.service.Fehlergrund;
import ch.janaclaudio.hochzeit.versand.service.Fortschritt;
import ch.janaclaudio.hochzeit.versand.service.Fortschritt.EtappenZustand;
import ch.janaclaudio.hochzeit.versand.service.Fortschritt.Zustand;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.EnumSource.Mode;
import org.springframework.context.support.ResourceBundleMessageSource;

/** Alle Texte, deren Schluessel aus einem Enum entsteht; ein fehlender wirft NoSuchMessageException (Story 3.7). */
class FortschrittTexteTest {

    private final ResourceBundleMessageSource quelle = quelle();
    private final FortschrittTexte texte = new FortschrittTexte(quelle);

    private static ResourceBundleMessageSource quelle() {
        ResourceBundleMessageSource quelle = new ResourceBundleMessageSource();
        quelle.setBasenames("messages", "admin");
        quelle.setDefaultEncoding("UTF-8");
        quelle.setFallbackToSystemLocale(false);
        return quelle;
    }

    @ParameterizedTest
    @EnumSource(Zustand.class)
    void jederZustandMitAllenEtappenZustaendenUndGruenden(Zustand zustand) {
        List<Fortschritt.Fehler> fehler = List.of(Fehlergrund.values()).stream()
                .map(g -> new Fortschritt.Fehler(g.ordinal(), null, g)).toList();

        FortschrittAntwort antwort = texte.antwort(new Fortschritt(1, "EINLADUNG", zustand, 70, 30, 35, 1,
                List.of(EtappenZustand.values()), Duration.ofSeconds(5), 500, fehler, 3, 2), Locale.GERMAN);

        assertThat(antwort.haupt()).isNotBlank();
        assertThat(antwort.ansage()).isNotBlank();
        assertThat(antwort.kacheln()).hasSize(EtappenZustand.values().length)
                .allSatisfy(k -> assertThat(k.text()).isNotBlank());
        assertThat(antwort.fehlerliste()).hasSize(Fehlergrund.values().length)
                .allSatisfy(e -> assertThat(e.grund()).isNotBlank());
        boolean statusLeer = zustand == Zustand.PAUSE || zustand == Zustand.FERTIG || zustand == Zustand.ABGEBROCHEN;
        assertThat(antwort.status().isEmpty()).isEqualTo(statusLeer);
    }

    /** Titel, Meldungen und „offene“-Link je Art; ohne Vorschau fuer eine neue Art wirft die Seite. */
    @ParameterizedTest
    @EnumSource(LaufTyp.class)
    void jedeArtVonLaufHatTexteUndVorschau(LaufTyp typ) {
        assertThat(text("admin.versand.titel." + typ)).isNotBlank();
        assertThat(text("admin.versand.erneut.gesendet." + typ)).contains("Anna");
        assertThat(text("admin.versand.erneut.fehlgeschlagen." + typ)).contains("Anna");
        assertThat(texte.antwort(new Fortschritt(7, typ.name(), Zustand.ABGEBROCHEN, 2, 1, 1, 1,
                List.of(EtappenZustand.ABGEBROCHEN), Duration.ZERO, 500, List.of(), 0, 1), Locale.GERMAN).offenePfad())
                .isEqualTo(switch (typ) {
                    case EINLADUNG -> "/admin/gaeste/einladungen";
                    case NEUE_LINKS -> "/admin/gaeste/neue-links?lauf=7";
                });
    }

    @ParameterizedTest
    @EnumSource(value = AbbruchErgebnis.class, mode = Mode.EXCLUDE, names = "ABGEBROCHEN")
    void jedesAbbruchErgebnis(AbbruchErgebnis ergebnis) {
        assertThat(text("admin.versand.abbrechen." + ergebnis)).isNotBlank();
    }

    @ParameterizedTest
    @EnumSource(value = ErneutErgebnis.Art.class, names = {"NOCH_UNTERWEGS", "IM_LAUF"})
    void hinweiseNachErneutSenden(ErneutErgebnis.Art art) {
        assertThat(text("admin.versand.erneut." + art)).contains("Anna");
    }

    @ParameterizedTest
    @EnumSource(LinkErgebnis.class)
    void jedesLinkErgebnis(LinkErgebnis ergebnis) {
        assertThat(text("admin.gaeste.link." + ergebnis)).contains("Anna");
    }

    @Test
    void abgebrocheneVerbindungSagtDassDieMailAngekommenSeinKann() {
        assertThat(texte.grund(Fehlergrund.VERBINDUNG_ABGEBROCHEN, Locale.GERMAN)).contains("trotzdem an");
        assertThat(texte.grund(Fehlergrund.NEUSTART, Locale.GERMAN)).contains("trotzdem an");
    }

    private String text(String schluessel) {
        return quelle.getMessage(schluessel, new Object[] {"Anna"}, Locale.GERMAN);
    }
}
