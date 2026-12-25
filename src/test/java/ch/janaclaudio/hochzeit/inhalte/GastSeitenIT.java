package ch.janaclaudio.hochzeit.inhalte;

import static ch.janaclaudio.hochzeit.common.Browser.csrf;
import static ch.janaclaudio.hochzeit.common.Browser.ort;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ch.janaclaudio.hochzeit.common.Bereich;
import ch.janaclaudio.hochzeit.common.Browser;
import ch.janaclaudio.hochzeit.common.Rolle;
import ch.janaclaudio.hochzeit.common.Sprache;
import ch.janaclaudio.hochzeit.gaeste.service.EigenerHaushalt;
import ch.janaclaudio.hochzeit.gaeste.service.GaesteVerwaltung;
import ch.janaclaudio.hochzeit.gaeste.service.GastAnsicht;
import ch.janaclaudio.hochzeit.gaeste.service.GastDaten;
import ch.janaclaudio.hochzeit.inhalte.service.GastSeite;
import ch.janaclaudio.hochzeit.rueckmeldung.service.AnmeldeschlussVerwaltung;
import ch.janaclaudio.hochzeit.testbasis.MariaDbKontext;
import ch.janaclaudio.hochzeit.testbasis.Testdaten;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * Startseite mit Login ueber echtes HTTP unter {@code /produktion} (Stories 3.3, 4.1 bis 4.3): persoenliche Begruessung,
 * Kurzvorstellung des Brautpaars, Navigation und Sektionen mit Info-Karten nur fuer eigene Bereiche,
 * Direktaufruf eines Bereichs (302/403/404/Login), Gaesteansicht des Admins,
 * Texte auf Franzoesisch und die Pruefung direkt am Service.
 */
@SpringBootTest(
        webEnvironment = WebEnvironment.RANDOM_PORT,
        properties = {
                "server.servlet.context-path=/produktion",
                Testdaten.ADMIN_EMAIL_PROPERTY,
                Testdaten.ADMIN_PASSWORT_PROPERTY})
@Import(MariaDbKontext.class)
class GastSeitenIT {

    private static final String KONTEXT = "/produktion";
    private static final String EMAIL = "anna@x.ch";
    private static final String PASSWORT = "Sonnenblume-42";
    private static final String OHNE_BEREICH =
            "Für euch ist noch kein Bereich freigeschaltet. Meldet euch bei uns, wenn ihr das nicht erwartet.";
    private static final String ADMIN_HINWEIS = "Du siehst die Seite wie ein Gast mit allen Rollen.";
    private static final Pattern NAVIGATIONSPUNKT =
            Pattern.compile("class=\"gast-navigation__link\" href=\"#([^\"]+)\">([^<]+)</a>");
    private static final Pattern SEKTION = Pattern.compile("<section[^>]* id=\"([^\"]+)\"");

    @Value("${local.server.port}")
    private int port;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private GaesteVerwaltung gaeste;

    @Autowired
    private PasswordEncoder passwortEncoder;

    @Autowired
    private GastSeite gastSeite;

    @Autowired
    private EigenerHaushalt eigenerHaushalt;

    @Autowired
    private AnmeldeschlussVerwaltung anmeldeschluss;

    private Browser browser;

    @BeforeEach
    void leer() {
        Testdaten.leereGaeste(jdbc);
        Testdaten.ohneAnmeldeschluss(jdbc);
        browser = Browser.http(port, KONTEXT);
    }

    // ------------------------------------------------------------ GET /

    @Test
    void teilRollenSehenNurIhreBereiche() throws Exception {
        gastAngemeldet(Rolle.APERO, Rolle.WUNSCHLISTE);

        HttpResponse<String> seite = browser.get("/");

        assertThat(seite.statusCode()).isEqualTo(200);
        assertThat(navigation(seite)).containsExactly("brautpaar=Brautpaar", "apero=Apéro",
                "rueckmeldung=Rückmeldung", "wunschliste=Wünsche");
        assertThat(sektionen(seite)).containsExactly("brautpaar", "apero", "rueckmeldung", "wunschliste");
        assertThat(seite.body())
                .contains("id=\"apero-titel\">Apéro im Schloss Hünegg</h2>", "id=\"wunschliste-titel\">Wünsche</h2>")
                .contains(">Hier findet ihr bald mehr.</p>")
                .contains("<h1 class=\"gast-namen\"", "id=\"countdown\"", ">Schön, dass ihr da seid!</p>")
                .contains("class=\"gast-sprachen\"")
                .contains("href=\"/produktion/?lang=fr\"")
                .containsPattern("/produktion/js/gast-navigation-[0-9a-f]{32}\\.js")
                .containsPattern("(?s)<form class=\"gast-navigation__abmelden\" method=\"post\""
                        + " action=\"/produktion/logout\">(?:(?!</form>).)*"
                        + "<input type=\"hidden\" name=\"_csrf\" value=\"[^\"]+\"")
                .doesNotContain("\"hochzeit", "#hochzeit", ">Hochzeit<", "\"ferien", "#ferien", "Ferien")
                .doesNotContain("Trinkhalle", "Matten", "Interlaken", "Toskana", "anlass-hochzeit", "anlass-ferien")
                .doesNotContain("gast-kopf", OHNE_BEREICH, ADMIN_HINWEIS, "/produktion/admin", "??")
                .doesNotContain("/produktion/login", "Meldet euch an");

        // Hamburger-Knopf und Menue gehoeren zusammen.
        Matcher menue = Pattern.compile("<div class=\"gast-navigation__menue[^\"]*\" id=\"([^\"]+)\"")
                .matcher(seite.body());
        assertThat(menue.find()).as("Menue mit id").isTrue();
        Matcher knopf = Pattern.compile("<button class=\"gast-navigation__knopf[^>]*>").matcher(seite.body());
        assertThat(knopf.find()).as("Hamburger-Knopf").isTrue();
        assertThat(knopf.group())
                .contains("data-bs-toggle=\"collapse\"")
                .contains("data-bs-target=\"#" + menue.group(1) + "\"")
                .contains("aria-controls=\"" + menue.group(1) + "\"");
    }

    @Test
    void ohneRolleKopfteilUndHinweis() throws Exception {
        gastAngemeldet();

        HttpResponse<String> seite = browser.get("/");

        assertThat(seite.statusCode()).isEqualTo(200);
        assertThat(navigation(seite)).isEmpty();
        assertThat(sektionen(seite)).isEmpty();
        assertThat(seite.body())
                .contains("<h1 class=\"gast-namen\"", "id=\"countdown\"", OHNE_BEREICH, "gast-navigation__abmelden")
                .contains("<p class=\"gast-gruss\">Willkommen, Anna!</p>")
                .doesNotContain("gast-eyebrow", "rautpaar", "portraet", "gast-navigation__liste")
                .doesNotContain("Hier findet ihr bald mehr.", "gast-anlass", "google", "/produktion/login", "??");
        for (Bereich bereich : Bereich.values()) {
            assertThat(seite.body()).doesNotContain("\"" + bereich.pfad(), "#" + bereich.pfad());
        }
    }

    @Test
    void gewaehlteSpracheFranzoesisch() throws Exception {
        gastAngemeldet(Rolle.HOCHZEIT);
        HttpResponse<String> seite = browser.get("/?lang=fr");
        assertThat(navigation(seite)).containsExactly("brautpaar=Les mariés", "hochzeit=Mariage",
                "rueckmeldung=Réponse");
        assertThat(seite.body())
                .contains("<html lang=\"fr-CH\"", ">Nous sommes ravis que vous soyez là !</p>",
                        "id=\"hochzeit-titel\">Mariage à la Trinkhalle</h2>")
                .contains(">Se déconnecter</button>")
                .contains("aria-label=\"Menu\"", "aria-label=\"Rubriques\"")
                .doesNotContain("??");
        assertThat(browser.get("/gast/ferien").body())
                .contains(">Accès refusé</h1>", ">Vers la page d’accueil</a>");

        jdbc.update("DELETE FROM konto_rolle WHERE konto_id IN (SELECT id FROM konto WHERE email = ?)", EMAIL);
        browser = Browser.http(port, KONTEXT);
        anmelden(EMAIL, PASSWORT);
        assertThat(browser.get("/?lang=fr").body())
                .contains("Aucune rubrique n’est encore accessible pour vous. Contactez-nous si cela vous surprend.");
    }

    // ------------------------------------------- Begruessung und Kurzvorstellung (Story 4.2)

    @Test
    void begruessungUndBrautpaarInAllenVierSprachen() throws Exception {
        gastAngemeldet(Rolle.WUNSCHLISTE);
        pruefeBrautpaar("de", "Willkommen, Anna!", "Brautpaar", "Porträt von ",
                "Die Braut", "Lacht am lautesten, plant am liebsten Reisen und findet überall ein Café mit Aussicht.",
                "Der Bräutigam", "Ruhig, neugierig und immer mit einer Thermoskanne Tee im Rucksack – für alle Fälle.");
        pruefeBrautpaar("fr", "Bienvenue, Anna\u00a0!", "Les mariés", "Portrait de ",
                "La mariée", "Rit le plus fort, adore planifier les voyages et trouve partout un café avec vue.",
                "Le marié", "Calme, curieux et toujours un thermos de thé dans le sac à dos – au cas où.");
        pruefeBrautpaar("it", "Un caloroso benvenuto, Anna!", "Gli sposi", "Ritratto di ",
                "La sposa", "Ride più forte di tutti, adora pianificare viaggi e trova ovunque un caffè con vista.",
                "Lo sposo", "Tranquillo, curioso e sempre con un thermos di tè nello zaino, per ogni evenienza.");
        pruefeBrautpaar("en", "Welcome, Anna!", "The couple", "Portrait of ",
                "The bride", "Laughs the loudest, loves planning trips and finds a café with a view wherever she goes.",
                "The groom", "Calm, curious and always with a thermos of tea in his backpack – just in case.");
    }

    private void pruefeBrautpaar(String sprache, String gruss, String titel, String alt, String braut, String brautText,
            String braeutigam, String braeutigamText) throws Exception {
        HttpResponse<String> seite = browser.get("/?lang=" + sprache);
        assertThat(sektionen(seite)).as(sprache).containsExactly("brautpaar", "wunschliste");
        assertThat(navigation(seite)).as(sprache).first().isEqualTo("brautpaar=" + titel);
        assertThat(seite.body()).as(sprache)
                .contains("<p class=\"gast-gruss\">" + gruss + "</p>", "id=\"brautpaar-titel\">" + titel + "</h2>")
                .containsPattern(portraet("jana", alt + "Jana", braut, "Jana", brautText))
                .containsPattern(portraet("claudio", alt + "Claudio", braeutigam, "Claudio", braeutigamText))
                .doesNotContain("gast-eyebrow", "??");
        String kopf = seite.body().substring(0, seite.body().indexOf("</head>"));
        assertThat(kopf).as(sprache).contains("<title>", "og:title").doesNotContain("Anna");
    }

    /** Bild, Alternativtext, Rolle, Name und Text in dieser Reihenfolge im selben {@code gast-portraet}-Block. */
    private static Pattern portraet(String bild, String alt, String rolle, String name, String text) {
        String imBlock = "(?:(?!class=\"gast-portraet\").)*?";
        return Pattern.compile("class=\"gast-portraet\">" + imBlock
                + "/img/portraet-" + bild + "-[0-9a-f]{32}\\.jpg\" alt=\"" + Pattern.quote(alt) + "\"" + imBlock
                + Pattern.quote(">" + rolle + "</p>") + imBlock
                + Pattern.quote(">" + name + "</h3>") + imBlock
                + Pattern.quote(">" + text + "</p>"), Pattern.DOTALL);
    }

    @Test
    void geaenderterVornameErscheintBeimNaechstenAufrufUnveraendertAlsText() throws Exception {
        GastAnsicht anna = gastAngemeldet(Rolle.APERO);
        assertThat(browser.get("/").body()).contains(">Willkommen, Anna!</p>");

        als("ROLE_ADMINISTRATOR", () -> gaeste.aendern(anna.id(), anna.haushaltVersion(), anna.kontoVersion(),
                new GastDaten("Muster", "<b>Zoë</b> {0} d’Arc 'x'", EMAIL, Set.of(Rolle.APERO), Sprache.DE)));
        assertThat(browser.get("/").body())
                .contains("<p class=\"gast-gruss\">Willkommen, &lt;b&gt;Zoë&lt;/b&gt; {0} d’Arc &#39;x&#39;!</p>")
                .doesNotContain("Anna", "<b>");
    }

    @Test
    void jedesKontoSiehtNurDenEigenenVornamen() throws Exception {
        als("ROLE_ADMINISTRATOR", () -> gaeste.erfassen(
                new GastDaten("Beispiel", "Bruno", "bruno@x.ch", Set.of(Rolle.APERO), Sprache.DE)));
        gastAngemeldet(Rolle.APERO);
        assertThat(browser.get("/").body()).contains(">Willkommen, Anna!</p>").doesNotContain("Bruno");

        jdbc.update("UPDATE konto SET passwort_hash = ? WHERE email = ?", passwortEncoder.encode(PASSWORT), "bruno@x.ch");
        browser = Browser.http(port, KONTEXT);
        anmelden("bruno@x.ch", PASSWORT);
        assertThat(browser.get("/").body()).contains(">Willkommen, Bruno!</p>").doesNotContain("Anna");
    }

    /** Hoechstens 720 x 720 und 80 KB, nachgeladen, mit Massen im HTML; keine Metadaten (EXIF, XMP, IPTC). */
    @Test
    void portraetsSindKleinUndOhneMetadaten() throws Exception {
        gastAngemeldet(Rolle.APERO);
        List<String> bilder = Pattern.compile(
                        "<img src=\"(/produktion/img/portraet-(?:jana|claudio)-[0-9a-f]{32}\\.jpg)\" alt=\"[^\"]+\"\\s+"
                                + "width=\"720\" height=\"720\" loading=\"lazy\">")
                .matcher(browser.get("/").body()).results().map(t -> t.group(1)).toList();
        assertThat(bilder).hasSize(2);
        for (String pfad : bilder) {
            pruefeBild(pfad, 720, 720, 80_000);
        }
    }

    private void pruefeBild(String pfad, int breite, int hoehe, int hoechstensBytes) throws Exception {
        HttpResponse<byte[]> antwort = HttpClient.newHttpClient().send(
                HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + pfad)).build(),
                HttpResponse.BodyHandlers.ofByteArray());
        assertThat(antwort.statusCode()).as(pfad).isEqualTo(200);
        assertThat(antwort.body().length).as(pfad).isLessThanOrEqualTo(hoechstensBytes);
        assertThat(new String(antwort.body(), StandardCharsets.ISO_8859_1)).as(pfad)
                .doesNotContain("Exif", "http://ns.adobe.com", "Photoshop");
        BufferedImage bild = ImageIO.read(new ByteArrayInputStream(antwort.body()));
        assertThat(bild.getWidth()).as(pfad).isEqualTo(breite);
        assertThat(bild.getHeight()).as(pfad).isEqualTo(hoehe);
    }

    // ------------------------------------------------------------ Anmeldeschluss (Story 5.1)

    @Test
    void anmeldeschlussInAllenVierSprachen() throws Exception {
        setzeAnmeldeschluss(LocalDate.of(2027, 5, 31));
        gastAngemeldet(Rolle.FERIEN);
        pruefeAnmeldeschluss("de", "Anmeldeschluss:", "Montag, 31. Mai 2027");
        pruefeAnmeldeschluss("fr", "Date limite de réponse\u00a0:", "lundi 31 mai 2027");
        pruefeAnmeldeschluss("it", "Termine per la risposta:", "lunedì 31 maggio 2027");
        pruefeAnmeldeschluss("en", "Reply deadline:", "Monday 31 May 2027");
    }

    private void pruefeAnmeldeschluss(String sprache, String beschriftung, String datum) throws Exception {
        assertThat(browser.get("/?lang=" + sprache).body()).as(sprache)
                .containsPattern("<p class=\"gast-anmeldeschluss\"><span>" + Pattern.quote(beschriftung)
                        + "</span>\\s*<time datetime=\"2027-05-31\">" + Pattern.quote(datum) + "</time></p>");
    }

    @Test
    void ohneGesetztesDatumKeineAngabe() throws Exception {
        gastAngemeldet(Rolle.APERO, Rolle.HOCHZEIT, Rolle.FERIEN);
        assertThat(browser.get("/").body()).doesNotContain("nmeldeschluss");
    }

    /** Der 7. August 2026 ist vergangen: Das Datum bleibt trotzdem sichtbar, aber nur mit Anlass-Rolle. */
    @Test
    void anmeldeschlussNurMitAnlassRolleAuchWennVergangen() throws Exception {
        setzeAnmeldeschluss(LocalDate.of(2026, 8, 7));
        assertThat(browser.get("/").body()).doesNotContain("nmeldeschluss", "2026-08-07");

        for (Rolle rolle : Rolle.values()) {
            pruefeSichtbarkeit(rolle != Rolle.WUNSCHLISTE, rolle);
        }
        pruefeSichtbarkeit(false);
    }

    private void pruefeSichtbarkeit(boolean sichtbar, Rolle... rollen) throws Exception {
        Testdaten.leereGaeste(jdbc);
        browser = Browser.http(port, KONTEXT);
        gast(rollen);
        anmelden(EMAIL, PASSWORT);
        String html = browser.get("/").body();
        assertThat(html.contains("Freitag, 7. August 2026")).as(Arrays.toString(rollen)).isEqualTo(sichtbar);
        assertThat(html.contains("nmeldeschluss")).as(Arrays.toString(rollen)).isEqualTo(sichtbar);
    }

    private void setzeAnmeldeschluss(LocalDate tag) {
        als("ROLE_ADMINISTRATOR", () -> anmeldeschluss.setzen(tag, 0, true));
    }

    // ------------------------------------------------------------ Info-Karten (Story 4.3)

    /** Jeder Text der Anlaesse steht in jeder Sprache auf der Seite, dazu das Datum im Format der Sprache. */
    @Test
    void infoKartenInAllenVierSprachen() throws Exception {
        gastAngemeldet(Rolle.APERO, Rolle.HOCHZEIT, Rolle.FERIEN);
        pruefeInfoKarten(Sprache.DE, "Samstag, 7. August 2027", "Apéro im Schloss Hünegg", "Hochzeit in der Trinkhalle",
                "Vorläufiges Programm – Änderungen möglich", "Ferien in der Toskana",
                "Noch nicht gebucht – wir melden uns, sobald wir mehr wissen.");
        pruefeInfoKarten(Sprache.FR, "samedi 7 août 2027", "Apéritif au château de Hünegg", "Mariage à la Trinkhalle",
                "Programme provisoire – sous réserve de modifications", "Vacances en Toscane",
                "Pas encore réservé – nous vous informerons dès que nous en saurons plus.");
        pruefeInfoKarten(Sprache.IT, "sabato 7 agosto 2027", "Aperitivo al castello di Hünegg",
                "Matrimonio alla Trinkhalle", "Programma provvisorio – possibili modifiche", "Vacanze in Toscana",
                "Non ancora prenotato – vi faremo sapere appena ne sapremo di più.");
        pruefeInfoKarten(Sprache.EN, "Saturday 7 August 2027", "Apéro at Hünegg Castle", "Wedding at the Trinkhalle",
                "Provisional programme – subject to change", "Holiday in Tuscany",
                "Not booked yet – we’ll let you know as soon as we know more.");
    }

    private void pruefeInfoKarten(Sprache sprache, String datum, String apero, String hochzeit, String vorlaeufig,
            String ferien, String unterkunft) throws Exception {
        HttpResponse<String> seite = browser.get("/?lang=" + sprache.code());
        assertThat(sektionen(seite)).as(sprache.code()).containsExactly("brautpaar", "apero", "hochzeit", "ferien",
                "rueckmeldung");
        assertThat(seite.body()).as(sprache.code()).doesNotContain("??");
        for (String[] karte : new String[][] {{"apero", apero}, {"hochzeit", hochzeit}}) {
            assertThat(sektion(seite, karte[0])).as(sprache.code())
                    .contains(">" + karte[1] + "</h2>", ">" + vorlaeufig + "</p>")
                    .contains("<time datetime=\"2027-08-07\">" + datum + "</time>");
        }
        assertThat(sektion(seite, "ferien")).as(sprache.code())
                .contains(">" + ferien + "</h2>", ">" + unterkunft + "</dd>")
                .doesNotContain(vorlaeufig);

        Properties texte = new Properties();
        String datei = sprache == Sprache.STANDARD ? "/messages.properties" : "/messages_" + sprache.code() + ".properties";
        try (Reader bundle = new InputStreamReader(getClass().getResourceAsStream(datei), StandardCharsets.UTF_8)) {
            texte.load(bundle);
        }
        List<String> schluessel = texte.stringPropertyNames().stream().filter(k -> k.startsWith("anlass.")).toList();
        assertThat(schluessel).hasSizeGreaterThan(30);
        for (String k : schluessel) {
            String[] teile = k.split("\\.");
            String ort = teile.length > 2 ? sektion(seite, teile[1]) : seite.body();
            assertThat(ort).as(sprache.code() + ": " + k).contains(texte.getProperty(k).replace("&", "&amp;"));
        }
    }

    @Test
    void aperoKarteMitProgrammUndKartenlink() throws Exception {
        gastAngemeldet(Rolle.APERO);
        assertThat(browser.get("/").body()).doesNotContain("Trinkhalle", "Matten", "Toskana");
        pruefeProgrammUndLink("apero", "Schloss Hünegg", "Schloss+H%C3%BCnegg+Hilterfingen",
                "14:00 Empfang im Schlosspark", "14:30 Apéro riche mit regionalen Spezialitäten",
                "15:30 Gruppenfoto am Seeufer", "17:00 Ende des Apéros");
    }

    @Test
    void hochzeitKarteMitProgrammUndKartenlink() throws Exception {
        gastAngemeldet(Rolle.HOCHZEIT);
        assertThat(browser.get("/").body()).doesNotContain("Hünegg", "Hilterfingen", "Toskana");
        pruefeProgrammUndLink("hochzeit", "Trinkhalle Matten", "Trinkhalle+Matten+bei+Interlaken",
                "18:00 Freie Trauung", "19:00 Nachtessen mit Reden", "21:30 Hochzeitstorte", "22:00 Tanz bis 02:00");
    }

    private void pruefeProgrammUndLink(String anlass, String ort, String suche, String... programm)
            throws Exception {
        String karte = sektion(browser.get("/"), anlass);
        assertThat(Pattern.compile("<li><time datetime=\"([^\"]+)\">\\1</time>\\s*<span>([^<]+)</span></li>").matcher(karte)
                .results().map(t -> t.group(1) + " " + t.group(2))).containsExactly(programm);
        assertThat(karte)
                .containsPattern("<a class=\"gast-knopf\" href=\""
                        + Pattern.quote("https://www.google.com/maps/search/?api=1&amp;query=" + suche)
                        + "\" target=\"_blank\"\\s+rel=\"noopener noreferrer\">")
                .contains("Karte öffnen<span", ">: " + ort + " (neuer Tab)</span>")
                .contains("<ul class=\"gast-info__programm\" role=\"list\">");
    }

    @Test
    void ferienAlsFaktenlisteOhneKartenlink() throws Exception {
        gastAngemeldet(Rolle.FERIEN);
        HttpResponse<String> seite = browser.get("/");
        assertThat(Pattern.compile("<dt>([^<]+)</dt>\\s*<dd>([^<]+)</dd>").matcher(sektion(seite, "ferien"))
                .results().map(t -> t.group(1) + ": " + t.group(2).split(" –| über")[0]))
                .containsExactly("Zeitraum: 9.–16. August 2027", "Unterkunft: Noch nicht gebucht",
                        "Anreise: Mit dem Auto");
        assertThat(seite.body()).doesNotContain("google", "_blank", "Borgo", "CHF", "Hünegg", "Trinkhalle");
    }

    /** Hoechstens 1200 x 800 und 130 KB, nachgeladen, mit Massen im HTML; keine Metadaten. */
    @Test
    void anlassFotosSindKleinUndOhneMetadaten() throws Exception {
        gastAngemeldet(Rolle.APERO, Rolle.HOCHZEIT, Rolle.FERIEN);
        List<String> bilder = Pattern.compile(
                        "<img class=\"gast-anlass__foto\" src=\"(/produktion/img/anlass-[a-z]+-[0-9a-f]{32}\\.jpg)\""
                                + " alt=\"[^\"]+\"\\s+width=\"1200\" height=\"800\" loading=\"lazy\">")
                .matcher(browser.get("/").body()).results().map(t -> t.group(1)).toList();
        assertThat(bilder).hasSize(3);
        for (String pfad : bilder) {
            pruefeBild(pfad, 1200, 800, 130_000);
        }
    }

    @Test
    void abgelaufeneSessionZeigtSeiteOhneLogin() throws Exception {
        gastAngemeldet(Rolle.APERO);
        browser.setzeCookie("JSESSIONID", "abgelaufen");

        HttpResponse<String> seite = browser.get("/");

        assertThat(seite.statusCode()).isEqualTo(200);
        assertThat(sektionen(seite)).isEmpty();
        assertThat(seite.body()).contains("href=\"/produktion/login\">Anmelden</a>")
                .doesNotContain("gast-navigation", "/produktion/logout");
    }

    // ------------------------------------------- GET /gast und /gast/{bereich}

    @Test
    void alteAdresseFuehrtAufDieStartseite() throws Exception {
        HttpResponse<String> anonym = browser.get("/gast");
        assertThat(anonym.statusCode()).isEqualTo(302);
        assertThat(ort(anonym)).endsWith(KONTEXT + "/login");

        browser = Browser.http(port, KONTEXT);
        gastAngemeldet(Rolle.APERO);
        HttpResponse<String> antwort = browser.get("/gast");
        assertThat(antwort.statusCode()).isEqualTo(302);
        assertThat(ort(antwort)).isEqualTo(KONTEXT + "/");
    }

    @Test
    void direktaufrufMitRolleSpringtZurSektion() throws Exception {
        gastAngemeldet(Rolle.HOCHZEIT);
        HttpResponse<String> antwort = browser.get("/gast/hochzeit");
        assertThat(antwort.statusCode()).isEqualTo(302);
        assertThat(ort(antwort)).isEqualTo(KONTEXT + "/#hochzeit");
    }

    @Test
    void direktaufrufOhneRolleGibt403() throws Exception {
        gastAngemeldet(Rolle.APERO);
        HttpResponse<String> antwort = browser.get("/gast/hochzeit");
        assertThat(antwort.statusCode()).isEqualTo(403);
        assertThat(antwort.body())
                .contains("<title>Kein Zugriff · Jana &amp; Claudio</title>", ">Kein Zugriff</h1>")
                .contains("<a class=\"gast-knopf\" href=\"/produktion/\">Zur Homepage</a>")
                .contains("class=\"gast-kopf\"", "class=\"gast-sprachen\"")
                .doesNotContain("og:", "??");
    }

    @Test
    void unbekannterBereichGibt404() throws Exception {
        gastAngemeldet(Rolle.APERO);
        HttpResponse<String> antwort = browser.get("/gast/irgendwas");
        assertThat(antwort.statusCode()).isEqualTo(404);
        assertThat(antwort.body())
                .contains("<a class=\"gast-knopf\" href=\"/produktion/\">Zur Homepage</a>");
        assertThat(browser.get("/gast/APERO").statusCode()).isEqualTo(404);
    }

    @Test
    void anonymZumLoginUndDanachZumBereich() throws Exception {
        gast(Rolle.HOCHZEIT);
        HttpResponse<String> anonym = browser.get("/gast/hochzeit");
        assertThat(anonym.statusCode()).isEqualTo(302);
        assertThat(ort(anonym)).endsWith(KONTEXT + "/login");

        URI ziel = URI.create(ort(anmelden(EMAIL, PASSWORT)));
        assertThat(ziel.getPath()).isEqualTo(KONTEXT + "/gast/hochzeit");
        String query = ziel.getQuery() == null ? "" : "?" + ziel.getQuery();
        assertThat(ort(browser.get("/gast/hochzeit" + query))).isEqualTo(KONTEXT + "/#hochzeit");
    }

    @Test
    void anonym403FuehrtZurHomepage() throws Exception {
        HttpResponse<String> antwort = browser.post("/datenschutz", Map.of());
        assertThat(antwort.statusCode()).isEqualTo(403);
        assertThat(antwort.body())
                .contains(">Kein Zugriff</h1>")
                .contains("<a class=\"gast-knopf\" href=\"/produktion/\">Zur Homepage</a>");
    }

    // ------------------------------------------------------------- Admin

    @Test
    void adminSiehtAlleBereicheUndKommtZurueck() throws Exception {
        anmelden(Testdaten.ADMIN_EMAIL, Testdaten.ADMIN_PASSWORT);
        assertThat(browser.get("/admin").body())
                .containsPattern("href=\"/produktion/\">\\s*<span class=\"nav-link-title\">Gästeansicht</span>")
                .contains("href=\"/produktion/\">Zur Gästeansicht</a>");

        List<String> alle = List.of("brautpaar", "apero", "hochzeit", "ferien", "rueckmeldung", "wunschliste");
        for (Sprache sprache : Sprache.values()) {
            HttpResponse<String> seite = browser.get("/?lang=" + sprache.code());
            assertThat(seite.statusCode()).isEqualTo(200);
            assertThat(sektionen(seite)).as(sprache.code()).isEqualTo(alle);
            assertThat(navigation(seite)).as(sprache.code()).hasSameSizeAs(alle);
            assertThat(seite.body()).as(sprache.code())
                    .contains("href=\"/produktion/admin\" lang=\"de-CH\">Admin</a>", ADMIN_HINWEIS)
                    .contains("<p class=\"gast-eyebrow\">")
                    .doesNotContain("gast-gruss", "??");
        }
        assertThat(ort(browser.get("/gast/ferien"))).isEqualTo(KONTEXT + "/#ferien");
    }

    // ------------------------------------------------------------ Service

    @Test
    void servicePrueftSelbst() {
        assertThat(als("ROLE_HOCHZEIT", () -> gastSeite.anker(Bereich.HOCHZEIT))).isEqualTo("hochzeit");
        assertThat(als("ROLE_ADMINISTRATOR", () -> gastSeite.anker(Bereich.HOCHZEIT))).isEqualTo("hochzeit");
        assertThatThrownBy(() -> als("ROLE_APERO", () -> gastSeite.anker(Bereich.HOCHZEIT)))
                .isInstanceOf(AccessDeniedException.class);

        assertThat(als("ROLE_FERIEN", () -> gastSeite.anlass(Bereich.FERIEN))).isPresent();
        assertThat(als("ROLE_WUNSCHLISTE", () -> gastSeite.anlass(Bereich.WUNSCHLISTE))).isEmpty();
        for (Bereich bereich : List.of(Bereich.APERO, Bereich.HOCHZEIT, Bereich.FERIEN)) {
            assertThatThrownBy(() -> als("ROLE_WUNSCHLISTE", () -> gastSeite.anlass(bereich))).as(bereich.name())
                    .isInstanceOf(AccessDeniedException.class);
        }
    }

    @Test
    void vornameNurMitAnmeldungUndLeerOhneHaushalt() {
        assertThat(als("ROLE_APERO", eigenerHaushalt::vorname)).isEmpty();

        SecurityContextHolder.getContext().setAuthentication(new AnonymousAuthenticationToken(
                "schluessel", "anonymousUser", AuthorityUtils.createAuthorityList("ROLE_ANONYMOUS")));
        try {
            assertThatThrownBy(eigenerHaushalt::vorname).isInstanceOf(AccessDeniedException.class);
            assertThatThrownBy(gastSeite::vorname).isInstanceOf(AccessDeniedException.class);
            assertThatThrownBy(gastSeite::zeigtBrautpaar).isInstanceOf(AccessDeniedException.class);
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    // ------------------------------------------------------------- Hilfen

    /** Navigationspunkte als {@code anker=Text}. */
    private static List<String> navigation(HttpResponse<String> seite) {
        return NAVIGATIONSPUNKT.matcher(seite.body()).results().map(t -> t.group(1) + "=" + t.group(2)).toList();
    }

    private static List<String> sektionen(HttpResponse<String> seite) {
        return SEKTION.matcher(seite.body()).results().map(t -> t.group(1)).toList();
    }

    /** HTML einer einzelnen Sektion. */
    private static String sektion(HttpResponse<String> seite, String anker) {
        Matcher m = Pattern.compile("<section[^>]* id=\"" + anker + "\".*?</section>", Pattern.DOTALL).matcher(seite.body());
        assertThat(m.find()).as("Sektion " + anker).isTrue();
        return m.group();
    }

    private GastAnsicht gastAngemeldet(Rolle... rollen) throws Exception {
        GastAnsicht gast = gast(rollen);
        assertThat(ort(anmelden(EMAIL, PASSWORT))).isEqualTo(KONTEXT + "/");
        return gast;
    }

    /** Gast mit Passwort; ohne Rolle wird die (beim Erfassen noetige) Rolle danach entfernt. */
    private GastAnsicht gast(Rolle... rollen) {
        Set<Rolle> erfasst = rollen.length == 0 ? Set.of(Rolle.APERO) : Set.of(rollen);
        GastAnsicht gast = als("ROLE_ADMINISTRATOR",
                () -> gaeste.erfassen(new GastDaten("Muster", "Anna", EMAIL, erfasst, Sprache.DE)));
        jdbc.update("UPDATE konto SET passwort_hash = ? WHERE email = ?", passwortEncoder.encode(PASSWORT), EMAIL);
        if (rollen.length == 0) {
            jdbc.update("DELETE FROM konto_rolle WHERE konto_id IN (SELECT id FROM konto WHERE email = ?)", EMAIL);
        }
        return gast;
    }

    private HttpResponse<String> anmelden(String email, String passwort) throws Exception {
        HttpResponse<String> login = browser.post("/login", Map.of(
                "email", email, "passwort", passwort, "_csrf", csrf(browser.get("/login"))));
        assertThat(login.statusCode()).isEqualTo(302);
        assertThat(ort(login)).doesNotContain("fehler");
        return login;
    }

    private static <T> T als(String authority, Supplier<T> aktion) {
        SecurityContextHolder.getContext().setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                "test@example.ch", null, AuthorityUtils.createAuthorityList(authority)));
        try {
            return aktion.get();
        } finally {
            SecurityContextHolder.clearContext();
        }
    }
}
