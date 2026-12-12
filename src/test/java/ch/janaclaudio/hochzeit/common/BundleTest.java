package ch.janaclaudio.hochzeit.common;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.StringReader;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Message-Bundles (Story 1.3): Gaestetexte in vier Sprachen mit identischen Schluesseln und
 * ohne leere Werte; jeder Schluessel aus einem Template existiert.
 */
class BundleTest {

    private static final Path RESSOURCEN = Path.of("src/main/resources");
    private static final Map<String, String> GAESTE_BUNDLES = Map.of(
            "de", "messages.properties",
            "fr", "messages_fr.properties",
            "it", "messages_it.properties",
            "en", "messages_en.properties");

    /** {@code #{schluessel}}; Vorverarbeitung {@code __${...}__} wird pro Sprachcode aufgeloest. */
    private static final Pattern MESSAGE_AUSDRUCK = Pattern.compile("#\\{((?:__\\$\\{[^}]*}__|[^}($])+?)\\s*(?:\\(|})");
    private static final Pattern VORVERARBEITUNG = Pattern.compile("__\\$\\{[^}]*}__");

    @Test
    void alleGaestebundlesHabenGleicheSchluessel() {
        assertThat(abweichungen(gaestebundles())).isEmpty();
    }

    @Test
    void keineLeerenWerte() {
        Map<String, Properties> bundles = new LinkedHashMap<>(gaestebundles());
        bundles.put("admin", lade("admin.properties"));
        assertThat(leereWerte(bundles)).isEmpty();
    }

    @Test
    void adminTexteNurImAdminBundle() {
        assertThat(lade("admin.properties").stringPropertyNames()).allMatch(k -> k.startsWith("admin."));
        assertThat(lade("messages.properties").stringPropertyNames()).noneMatch(k -> k.startsWith("admin."));
    }

    @Test
    void templateSchluesselExistieren() {
        Set<String> bekannt = new TreeSet<>(lade("messages.properties").stringPropertyNames());
        bekannt.addAll(lade("admin.properties").stringPropertyNames());

        Set<String> verwendet = new TreeSet<>();
        TemplateRegelnTest.TEMPLATE_ORDNER.stream()
                .flatMap(o -> TemplateRegelnTest.dateien(o, ".html"))
                .forEach(t -> verwendet.addAll(schluessel(TemplateRegelnTest.lies(t))));

        assertThat(verwendet).contains("fehler.404.text", "sprache.kurz.fr", "admin.nav.uebersicht");
        assertThat(verwendet).as("Schluessel ohne Eintrag").isSubsetOf(bekannt);
    }

    /** Schluessel, die nicht in allen Bundles vorkommen, mit den Sprachen, in denen sie fehlen. */
    static List<String> abweichungen(Map<String, Properties> bundles) {
        Set<String> alle = new TreeSet<>();
        bundles.values().forEach(p -> alle.addAll(p.stringPropertyNames()));
        List<String> fehler = new ArrayList<>();
        for (String schluessel : alle) {
            bundles.forEach((sprache, p) -> {
                if (!p.containsKey(schluessel)) {
                    fehler.add(schluessel + " fehlt in " + sprache);
                }
            });
        }
        return fehler;
    }

    static List<String> leereWerte(Map<String, Properties> bundles) {
        List<String> fehler = new ArrayList<>();
        bundles.forEach((name, p) -> p.stringPropertyNames().stream()
                .filter(k -> p.getProperty(k).isBlank())
                .sorted()
                .forEach(k -> fehler.add(name + ": " + k)));
        return fehler;
    }

    /** Alle Message-Schluessel eines Templates; {@code __${..}__} wird fuer jede Sprache ersetzt. */
    static Set<String> schluessel(String html) {
        Set<String> ergebnis = new TreeSet<>();
        Matcher m = MESSAGE_AUSDRUCK.matcher(html);
        while (m.find()) {
            String roh = m.group(1).strip();
            if (VORVERARBEITUNG.matcher(roh).find()) {
                for (Sprache s : Sprache.values()) {
                    ergebnis.add(VORVERARBEITUNG.matcher(roh).replaceAll(s.code()));
                }
            } else {
                ergebnis.add(roh);
            }
        }
        return ergebnis;
    }

    private static Map<String, Properties> gaestebundles() {
        Map<String, Properties> bundles = new LinkedHashMap<>();
        for (Sprache s : Sprache.values()) {
            bundles.put(s.code(), lade(GAESTE_BUNDLES.get(s.code())));
        }
        return bundles;
    }

    private static Properties lade(String datei) {
        return ladeText(TemplateRegelnTest.lies(RESSOURCEN.resolve(datei)));
    }

    static Properties ladeText(String text) {
        Properties p = new Properties();
        try {
            p.load(new StringReader(text));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return p;
    }

    @Nested
    class RegelnErkennenVerstoesse {

        @Test
        void schluesselNurInEinerSprache() {
            Map<String, Properties> bundles = new LinkedHashMap<>();
            bundles.put("de", ladeText("a=1"));
            bundles.put("fr", ladeText("a=1\nnur.fr=2"));
            assertThat(abweichungen(bundles)).containsExactly("nur.fr fehlt in de");
        }

        @Test
        void leererWert() {
            assertThat(leereWerte(Map.of("de", ladeText("a=\nb=x")))).containsExactly("de: a");
        }

        @Test
        void schluesselAusTemplate() {
            assertThat(schluessel("<p th:text=\"#{a.b}\" th:title=\"|#{c} · #{d.e('x')}|\"></p>"
                    + "<a th:text=\"#{sprache.kurz.__${s.code()}__}\"></a>"))
                    .containsExactly("a.b", "c", "d.e", "sprache.kurz.de", "sprache.kurz.en",
                            "sprache.kurz.fr", "sprache.kurz.it");
        }
    }
}
