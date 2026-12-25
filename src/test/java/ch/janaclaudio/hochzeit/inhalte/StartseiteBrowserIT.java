package ch.janaclaudio.hochzeit.inhalte;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.assertj.core.api.Assertions.assertThat;

import ch.janaclaudio.hochzeit.common.Rolle;
import ch.janaclaudio.hochzeit.common.Sprache;
import ch.janaclaudio.hochzeit.gaeste.service.GaesteVerwaltung;
import ch.janaclaudio.hochzeit.gaeste.service.GastDaten;
import ch.janaclaudio.hochzeit.rueckmeldung.service.AnmeldeschlussVerwaltung;
import ch.janaclaudio.hochzeit.testbasis.Chromium;
import ch.janaclaudio.hochzeit.testbasis.MariaDbKontext;
import ch.janaclaudio.hochzeit.testbasis.Testdaten;
import ch.janaclaudio.hochzeit.testbasis.UhrKontext;
import ch.janaclaudio.hochzeit.testbasis.UhrKontext.StellbareUhr;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Request;
import com.microsoft.playwright.Route;
import com.microsoft.playwright.options.LoadState;
import com.microsoft.playwright.options.ReducedMotion;
import com.microsoft.playwright.options.Sizes;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * Startseite im echten Browser, meist bei 390 px (Stories 4.1 bis 4.3): {@code js/countdown.js},
 * {@code js/gast-navigation.js}, Layout und das Gewicht des ersten Aufrufs. Die Uhren
 * von Server und Browser stehen auf demselben Zeitpunkt.
 */
@SpringBootTest(
        webEnvironment = WebEnvironment.RANDOM_PORT,
        properties = {
                "server.servlet.context-path=/produktion",
                Testdaten.ADMIN_EMAIL_PROPERTY,
                Testdaten.ADMIN_PASSWORT_PROPERTY})
@Import({MariaDbKontext.class, UhrKontext.class})
@Timeout(120)
class StartseiteBrowserIT {

    /** 07.08.2027 00:00 in Zuerich. */
    private static final Instant ZIEL = Instant.parse("2027-08-06T22:00:00Z");
    private static final Instant ENDE = ZIEL.plus(Duration.ofDays(1));
    private static final String HEUTE = "Heute ist unser grosser Tag!";
    private static final String DANACH = "Wir haben Ja gesagt.";
    /** Hoechstens so viele Bytes beim ersten Aufruf: bei 1.6 Mbit/s rund 2 s, plus Verbindungsaufbau unter 3 s. */
    private static final long BUDGET = 400_000;

    /** Anker aller Navigationspunkte in Reihenfolge. */
    private static final List<String> SEKTIONEN =
            List.of("brautpaar", "apero", "hochzeit", "ferien", "rueckmeldung", "wunschliste");
    private static final String GAST_EMAIL = "anna@x.ch";
    private static final String GAST_PASSWORT = "Sonnenblume-42";

    private static Chromium chromium;

    @Value("${local.server.port}")
    private int port;

    @Autowired
    private StellbareUhr uhr;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private GaesteVerwaltung gaeste;

    @Autowired
    private PasswordEncoder passwortEncoder;

    @Autowired
    private AnmeldeschlussVerwaltung anmeldeschluss;

    @BeforeAll
    static void starten() {
        chromium = new Chromium();
    }

    @AfterAll
    static void beenden() {
        chromium.close();
    }

    @AfterEach
    void aufraeumen() {
        Testdaten.ohneAnmeldeschluss(jdbc);
        chromium.schliesseSeiten();
    }

    // ----------------------------------------------------------------- Countdown

    @Test
    void countdownTicktJedeSekundeMitFuehrenderNull() {
        Page seite = startseite(chromium.handy(),
                ZIEL.minus(Duration.ofDays(9).plusHours(10).plusMinutes(9).plusSeconds(11)));
        pruefeKacheln(seite, "9", "10", "09", "11");

        seite.clock().runFor(1000);
        pruefeKacheln(seite, "9", "10", "09", "10");
        seite.clock().runFor(1000);
        pruefeKacheln(seite, "9", "10", "09", "09");
        seite.clock().runFor(10_000);
        pruefeKacheln(seite, "9", "10", "08", "59");
        assertThat(kachel(seite, "sekunden")).isVisible();
    }

    @Test
    void countdownWechseltAufHeuteUndUmMitternachtAufDanach() {
        Page seite = startseite(chromium.handy(), ZIEL.minusSeconds(2));
        pruefeKacheln(seite, "0", "00", "00", "02");
        seite.clock().runFor(1000);
        pruefeKacheln(seite, "0", "00", "00", "01");

        seite.clock().runFor(1000);
        assertThat(fertig(seite)).hasText(HEUTE);
        assertThat(seite.locator(".gast-countdown")).hasCount(0);

        seite.clock().fastForward(Duration.between(ZIEL, ENDE).minusSeconds(1).toMillis());
        assertThat(fertig(seite)).hasText(HEUTE);
        seite.clock().runFor(1000);
        assertThat(fertig(seite)).hasText(DANACH);
        assertThat(fertig(seite)).hasCount(1);
    }

    @Test
    void amTagGeladeneSeiteWechseltUmMitternacht() {
        Page seite = startseite(chromium.handy(), ENDE.minusSeconds(3));
        assertThat(fertig(seite)).hasText(HEUTE);
        // Dasselbe Element bleibt stehen, nur der Text wechselt.
        seite.locator("#countdown").evaluate("e => e.dataset.probe = 'ja'");

        seite.clock().runFor(2000);
        assertThat(fertig(seite)).hasText(HEUTE);
        seite.clock().runFor(1000);
        assertThat(fertig(seite)).hasText(DANACH);
        assertThat(fertig(seite)).hasAttribute("data-probe", "ja");
    }

    @Test
    void beiReduzierterBewegungNurMinuetlichUndOhneSekunden() {
        Page seite = startseite(chromium.handy(o -> o.setReducedMotion(ReducedMotion.REDUCE)),
                ZIEL.minus(Duration.ofHours(3).plusMinutes(4).plusSeconds(5)));
        assertThat(kachel(seite, "sekunden")).isHidden();
        assertThat(kachel(seite, "minuten")).hasText("04");

        seite.clock().runFor(59_000);
        assertThat(kachel(seite, "minuten")).hasText("04");
        seite.clock().runFor(1000);
        assertThat(kachel(seite, "minuten")).hasText("03");
        assertThat(kachel(seite, "stunden")).hasText("03");
        assertThat(kachel(seite, "tage")).hasText("0");
    }

    @Test
    void ohneJavaScriptBleibtDasDatumLesbar() {
        uhr.stelle(ZIEL.minus(Duration.ofDays(9)));
        Page seite = chromium.handy(o -> o.setJavaScriptEnabled(false));
        seite.navigate(basis() + "/");

        assertThat(seite.locator(".gast-datum")).isVisible();
        assertThat(seite.locator(".gast-datum")).hasText("Samstag, 7. August 2027");
        assertThat(kachel(seite, "tage")).hasText("–");
        assertThat(seite.locator(".gast-start__anmelden")).isVisible();
    }

    // -------------------------------------------------------------------- Layout

    /** Ohne Scrollen sichtbar, auch wenn die Leisten des Handy-Browsers Platz wegnehmen (664 px). */
    @Test
    void anmeldenIstAmHandyOhneScrollenSichtbar() {
        uhr.stelle(ZIEL.minus(Duration.ofDays(225)));
        for (int hoehe : new int[] {844, 664}) {
            Page seite = chromium.handy(o -> o.setViewportSize(390, hoehe).setReducedMotion(ReducedMotion.REDUCE));
            for (String sprache : List.of("de", "fr", "it", "en")) {
                seite.navigate(basis() + "/?lang=" + sprache);
                var knopf = seite.locator(".gast-start__anmelden").boundingBox();
                assertThat(knopf.y + knopf.height).as(sprache + " bei " + hoehe).isLessThanOrEqualTo(hoehe);
                assertThat(seite.locator(".gast-start__foto").boundingBox().height).as("Foto bei " + hoehe)
                        .isGreaterThanOrEqualTo(hoehe * 0.33);
            }
        }
    }

    /** Ohne Scrollen sichtbar: am Handy hoch (auch mit Browserleisten, 664 px) und quer, wo der Text darunter entfaellt. */
    @Test
    void anmeldeschlussIstAmHandySichtbar() {
        Testdaten.ohneAnmeldeschluss(jdbc);
        alsAdmin(() -> anmeldeschluss.setzen(LocalDate.of(2027, 5, 31), 0, true));
        for (int[] fenster : new int[][] {{390, 844}, {390, 664}, {844, 390}}) {
            Page seite = chromium.handy(o -> o.setViewportSize(fenster[0], fenster[1])
                    .setReducedMotion(ReducedMotion.REDUCE));
            meldeGastAn(seite, "Anna", Rolle.APERO);
            for (Sprache sprache : Sprache.values()) {
                seite.navigate(basis() + "/?lang=" + sprache.code());
                String fall = sprache.code() + " bei " + fenster[0] + " x " + fenster[1];
                Locator angabe = seite.locator(".gast-anmeldeschluss");
                assertThat(angabe).isVisible();
                var kasten = angabe.boundingBox();
                assertThat(kasten.y + kasten.height).as(fall).isLessThanOrEqualTo(fenster[1]);
                pruefeKeinSeitlichesScrollen(seite, fall);
            }
        }
    }

    // ---------------------------------------------------------------- Navigation

    @Test
    void tippenAufBereichSchliesstDasMenueUndZeigtDieSektion() {
        Page seite = angemeldet(chromium.handy());
        for (String anker : SEKTIONEN) {
            oeffneMenue(seite);
            menue(seite).locator("a[href='#" + anker + "']").tap();

            pruefeGeschlossen(seite);
            assertThat(seite).hasURL(basis() + "/#" + anker);
            Locator titel = seite.locator("#" + anker + "-titel");
            assertThat(titel).isInViewport();
            double unterkante = seite.locator(".gast-navigation").evaluate("e => e.getBoundingClientRect().bottom")
                    instanceof Number n ? n.doubleValue() : 0;
            assertThat(unterkante).as("Navigation klebt oben").isBetween(60.0, 80.0);
            assertThat(titel.boundingBox().y).as(anker + " nicht verdeckt").isGreaterThanOrEqualTo(unterkante);
            // Auch am Seitenende, wo kurze Sektionen den oberen Rand nicht erreichen.
            pruefeMarkiert(seite, anker);
        }
    }

    @Test
    void escapeSchliesstDasMenueUndDerFokusStehtAufDemKnopf() {
        Page seite = angemeldet(chromium.handy());
        oeffneMenue(seite);
        menue(seite).locator("a").first().focus();

        seite.keyboard().press("ArrowDown");
        // Laenger als das Zuklappen: Eine andere Taste darf das Menue nicht schliessen.
        seite.waitForTimeout(500);
        assertThat(menue(seite)).isVisible();
        seite.keyboard().press("Escape");

        pruefeGeschlossen(seite);
        assertThat(knopf(seite)).isFocused();
    }

    @Test
    void escapeBeiGeschlossenemMenueAendertDenFokusNicht() {
        Page seite = angemeldet(chromium.handy());
        seite.locator(".gast-fuss a").first().focus();
        seite.keyboard().press("Escape");
        assertThat(seite.locator(".gast-fuss a").first()).isFocused();
    }

    @Test
    void tippenDanebenSchliesstTippenImMenueNicht() {
        Page seite = angemeldet(chromium.handy());
        oeffneMenue(seite);

        // Leerer Rand des Menues und der Knopf selbst zaehlen nicht als daneben.
        menue(seite).tap(new Locator.TapOptions().setPosition(3, 3));
        knopf(seite).dispatchEvent("pointerup");
        seite.waitForTimeout(500);
        assertThat(menue(seite)).isVisible();
        assertThat(knopf(seite)).hasAttribute("aria-expanded", "true");

        seite.touchscreen().tap(195, 830);
        pruefeGeschlossen(seite);
    }

    /** Ein Tipp waehrend des Aufklappens geht nicht verloren: Das Menue schliesst, sobald es offen ist. */
    @Test
    void tippenWaehrendDesAufklappensSchliesstDanach() {
        Page seite = angemeldet(chromium.handy());
        seite.evaluate("() => { document.querySelector('.gast-navigation__knopf').click();"
                + " document.querySelector('#gast-menue a[href=\"#apero\"]').click(); }");
        pruefeGeschlossen(seite);
        assertThat(seite.locator("#apero-titel")).isInViewport();
    }

    // -------------------------------------------------- Markierung der aktuellen Sektion

    /** Wer scrollt, sieht genau den Punkt der Sektion am oberen Rand markiert, abwaerts wie aufwaerts. */
    @Test
    void scrollenMarkiertGenauDieAktuelleSektionInBeideRichtungen() {
        Page seite = meldeAn(desktop(600));
        pruefeMarkiert(seite, null);

        scrolleZu(seite, "brautpaar", 200);
        pruefeMarkiert(seite, null);
        List<String> erreichbar = SEKTIONEN.subList(0, SEKTIONEN.size() - 1);
        for (String anker : erreichbar) {
            scrolleZu(seite, anker, 0);
            pruefeMarkiert(seite, anker);
        }
        scrolleAnsEnde(seite);
        pruefeMarkiert(seite, SEKTIONEN.getLast());
        for (String anker : erreichbar.reversed()) {
            scrolleZu(seite, anker, 0);
            pruefeMarkiert(seite, anker);
        }
        seite.evaluate("() => window.scrollTo({top: 0, behavior: 'instant'})");
        pruefeMarkiert(seite, null);
    }

    @Test
    void angetipptesZielAmSeitenendeGiltBisZumWegscrollen() {
        // So hoch, dass die vorletzte Sektion (Rueckmeldung) den oberen Rand nicht erreicht: Der Sprung endet am Seitenende.
        Page seite = meldeAn(desktop(1600));
        String vorletzte = SEKTIONEN.get(SEKTIONEN.size() - 2);
        menue(seite).locator("a[href='#" + vorletzte + "']").click();
        warteAufSeitenende(seite);
        pruefeMarkiert(seite, vorletzte);

        scrolleZu(seite, "brautpaar", 0);
        pruefeMarkiert(seite, "brautpaar");
        scrolleAnsEnde(seite);
        pruefeMarkiert(seite, SEKTIONEN.getLast());
    }

    /** Der Sprung kam mitten auf der Seite an: Danach zaehlt am Seitenende die letzte Sektion, nicht das Ziel. */
    @Test
    void angekommenesZielGiltAmSeitenendeNichtMehr() {
        Page seite = desktop(600);
        meldeGastAn(seite, "Anna", Rolle.WUNSCHLISTE);
        menue(seite).locator("a[href='#brautpaar']").click();
        seite.waitForFunction("() => document.getElementById('brautpaar').getBoundingClientRect().top"
                + " <= document.querySelector('.gast-navigation').getBoundingClientRect().bottom + 1");
        pruefeMarkiert(seite, "brautpaar");

        scrolleAnsEnde(seite);
        pruefeMarkiert(seite, "wunschliste");
    }

    @Test
    void direktGeladenesZielAmSeitenendeIstMarkiert() {
        // So hoch, dass die vorletzte Sektion (Rueckmeldung) den oberen Rand nicht erreicht: Der Sprung endet am Seitenende.
        Page seite = meldeAn(desktop(1600));
        String vorletzte = SEKTIONEN.get(SEKTIONEN.size() - 2);
        seite.navigate(basis() + "/gast/" + vorletzte);
        assertThat(seite).hasURL(basis() + "/#" + vorletzte);
        warteAufSeitenende(seite);
        pruefeMarkiert(seite, vorletzte);
    }

    /** Nicht nur ueber die Farbe: Der markierte Punkt ist unterstrichen. */
    @Test
    void markierungIstUnterstrichen() {
        Page seite = meldeAn(desktop(800));
        seite.navigate(basis() + "/#brautpaar");
        pruefeMarkiert(seite, "brautpaar");
        assertThat(menue(seite).locator("[aria-current]")).hasCSS("text-decoration-line", "underline");
        assertThat(menue(seite).locator("a[href='#apero']")).hasCSS("text-decoration-line", "none");
    }

    // -------------------------------------------------------------- Desktop und quer

    /** Alle Punkte (Admin) auf einer Zeile ab 1200 px, darunter das Klappmenue. */
    @Test
    void navigationIstAb1200PixelEinzeiligInAllenSprachen() {
        Page seite = meldeAn(chromium.handy(o -> o.setViewportSize(1200, 800).setIsMobile(false).setHasTouch(false)));
        for (Sprache sprache : Sprache.values()) {
            seite.navigate(basis() + "/?lang=" + sprache.code());
            assertThat(knopf(seite)).isHidden();
            assertThat(menue(seite).locator(".gast-navigation__liste a")).hasCount(SEKTIONEN.size() + 1);
            assertThat(hoehe(seite, ".gast-navigation")).as(sprache.code()).isEqualTo(64);
            assertThat(seite.evaluate("""
                    () => {
                      const alle = [...document.querySelectorAll('.gast-navigation .container > *,'
                          + ' .gast-navigation__menue > *, .gast-navigation__liste > li')]
                          .filter(e => e.offsetWidth > 0).map(e => e.getBoundingClientRect());
                      const rand = document.querySelector('.gast-navigation .container').getBoundingClientRect();
                      const mitte = r => r.top + r.height / 2;
                      const marke = document.querySelector('.gast-navigation .gast-marke').getBoundingClientRect();
                      const liste = document.querySelector('.gast-navigation__liste').getBoundingClientRect();
                      return alle.every(r => Math.abs(mitte(r) - mitte(alle[0])) < 3 && r.right <= rand.right)
                          && liste.left >= marke.right;
                    }""")).as(sprache.code() + " einzeilig").isEqualTo(true);
            pruefeKeinSeitlichesScrollen(seite, sprache.code());
        }
        seite.setViewportSize(1199, 800);
        assertThat(knopf(seite)).isVisible();
        assertThat(menue(seite)).isHidden();
    }

    /** Langer Vorname ohne Leerzeichen: Er bricht um, am Handy und am Desktop, und verdeckt nichts. */
    @Test
    void langerVornameBrichtUmOhneSeitlichesScrollen() {
        for (Page seite : List.of(chromium.handy(), desktop(700))) {
            meldeGastAn(seite, "W".repeat(100), Rolle.APERO, Rolle.HOCHZEIT, Rolle.FERIEN, Rolle.WUNSCHLISTE);
            for (Sprache sprache : Sprache.values()) {
                seite.navigate(basis() + "/?lang=" + sprache.code());
                Locator gruss = seite.locator(".gast-gruss");
                assertThat(gruss).containsText("W".repeat(100));
                pruefeKeinSeitlichesScrollen(seite, sprache.code());
                assertThat(gruss.boundingBox().y).as(sprache.code())
                        .isGreaterThanOrEqualTo(hoehe(seite, ".gast-navigation"));
                var notiz = seite.locator(".gast-notiz").boundingBox();
                assertThat(notiz.y + notiz.height).as(sprache.code())
                        .isLessThanOrEqualTo(seite.locator("#brautpaar").boundingBox().y);
            }
        }
    }

    @Test
    void portraetsAmHandyUntereinanderAmDesktopNebeneinander() {
        Page handy = angemeldet(chromium.handy());
        pruefeKeinSeitlichesScrollen(handy, "Handy");
        var bilder = handy.locator(".gast-portraet__bild");
        assertThat(bilder.nth(1).boundingBox().y).isGreaterThan(bilder.nth(0).boundingBox().y + 200);

        Page desktop = meldeAn(desktop(800));
        var gross = desktop.locator(".gast-portraet__bild");
        assertThat(gross.nth(1).boundingBox().y).isEqualTo(gross.nth(0).boundingBox().y);
        assertThat(gross.nth(0).boundingBox().width).isBetween(250.0, 360.0);
    }

    /** Am Handy steht das Foto ueber der Karte, auch mit den laengsten Texten ragt nichts hinaus. */
    @Test
    void infoKartenAmHandyEinspaltigInAllenSprachen() {
        Page seite = angemeldet(chromium.handy());
        for (Sprache sprache : Sprache.values()) {
            seite.navigate(basis() + "/?lang=" + sprache.code());
            pruefeKeinSeitlichesScrollen(seite, sprache.code());
            for (String anlass : List.of("apero", "hochzeit", "ferien")) {
                var foto = seite.locator("#" + anlass + " .gast-anlass__foto").boundingBox();
                var karte = seite.locator("#" + anlass + " .gast-info").boundingBox();
                assertThat(foto.y + foto.height).as(sprache + " " + anlass).isLessThan(karte.y);
                assertThat(karte.x).as(sprache + " " + anlass).isEqualTo(foto.x);
            }
        }
        assertThat(seite.locator("#apero .gast-info__antworten").boundingBox().height).isGreaterThanOrEqualTo(44);
    }

    @Test
    void infoKartenAb992PixelImZickzack() {
        Page seite = meldeAn(chromium.handy(o -> o.setViewportSize(992, 800).setIsMobile(false).setHasTouch(false)));
        for (Sprache sprache : Sprache.values()) {
            seite.navigate(basis() + "/?lang=" + sprache.code());
            pruefeKeinSeitlichesScrollen(seite, sprache.code());
            for (String anlass : List.of("apero", "hochzeit", "ferien")) {
                var foto = seite.locator("#" + anlass + " .gast-anlass__foto").boundingBox();
                var karte = seite.locator("#" + anlass + " .gast-info").boundingBox();
                assertThat(foto.x < karte.x).as(sprache + " " + anlass).isEqualTo(!anlass.equals("hochzeit"));
                assertThat(Math.abs(foto.x - karte.x)).as(sprache + " " + anlass).isGreaterThan(foto.width);
                assertThat(foto.y).as(sprache + " " + anlass).isLessThan(karte.y + karte.height);
                assertThat(karte.y).as(sprache + " " + anlass).isLessThan(foto.y + foto.height);
            }
        }
        assertThat(seite.locator("#apero .gast-anlass__foto")).hasCSS("filter", "sepia(0.08)");
        assertThat(seite.locator("#hochzeit .gast-anlass__foto")).hasCSS("filter", "sepia(0.08)");
        assertThat(seite.locator("#ferien .gast-anlass__foto")).hasCSS("filter", "sepia(0.08)");
        seite.setViewportSize(991, 800);
        assertThat(seite.locator("#hochzeit .gast-info").boundingBox().x)
                .isEqualTo(seite.locator("#hochzeit .gast-anlass__foto").boundingBox().x);
    }

    // --------------------------------------------------------- Rueckmeldung (Story 5.2)

    @Test
    void jetztAntwortenZeigtDieSektionUnterDerNavigation() {
        Page seite = angemeldet(chromium.handy());
        for (String anlass : List.of("apero", "hochzeit", "ferien")) {
            scrolleZu(seite, anlass, 0);
            seite.locator("#" + anlass + " .gast-info__antworten").tap();
            assertThat(seite).hasURL(basis() + "/#rueckmeldung");
            Locator titel = seite.locator("#rueckmeldung-titel");
            assertThat(titel).isInViewport();
            assertThat(titel.boundingBox().y).as(anlass).isGreaterThanOrEqualTo(hoehe(seite, ".gast-navigation"));
            pruefeMarkiert(seite, "rueckmeldung");
        }
    }

    /** Steht das Ziel schon in der Adresse, gibt es kein hashchange; markiert wird es trotzdem. */
    @Test
    void jetztAntwortenNochmalsMarkiertAmSeitenendeDieRueckmeldung() {
        Page seite = meldeAn(desktop(1600));
        for (int i = 0; i < 2; i++) {
            scrolleZu(seite, "apero", 0);
            pruefeMarkiert(seite, "apero");
            seite.locator("#apero .gast-info__antworten").click();
            warteAufSeitenende(seite);
            assertThat(seite).hasURL(basis() + "/#rueckmeldung");
            pruefeMarkiert(seite, "rueckmeldung");
        }
    }

    /** Vom Ausfuellen bis zum Aendern in jeder Sprache: kein seitliches Scrollen, Tippziele mindestens 44 px. */
    @Test
    void amHandyAntwortenInAllenSprachen() {
        for (Sprache sprache : Sprache.values()) {
            Page seite = chromium.handy(o -> o.setReducedMotion(ReducedMotion.REDUCE));
            meldeGastAn(seite, "Anna", Rolle.APERO, Rolle.HOCHZEIT, Rolle.FERIEN);
            seite.navigate(basis() + "/?lang=" + sprache.code());
            Locator formular = seite.locator(".gast-rueckmeldung");
            Locator senden = formular.locator("button[type=submit]");
            pruefeKeinSeitlichesScrollen(seite, sprache + " leer");
            for (Locator ziel : formular.locator("label:has(input), select, textarea, button").all()) {
                assertThat(ziel.boundingBox().height).as(sprache.code()).isGreaterThanOrEqualTo(44);
            }

            senden.tap();
            assertThat(formular.locator(".gast-formular__fehler")).hasCount(3);
            assertThat(seite).hasURL(basis() + "/#rueckmeldung");
            assertThat(seite.locator("#rueckmeldung-titel")).isInViewport();
            pruefeKeinSeitlichesScrollen(seite, sprache + " Fehler");

            waehle(seite, "APERO", "ja");
            waehle(seite, "HOCHZEIT", "nein");
            waehle(seite, "FERIEN", "ja");
            formular.locator("select").selectOption("3");
            formular.locator("textarea").fill("Zeile 1\nZeile 2");
            senden.tap();
            assertThat(seite.locator(".gast-meldung--ok")).isInViewport();
            assertThat(formular.locator(".gast-antwort--ja")).hasCount(2);
            assertThat(formular.locator("select")).hasValue("3");
            assertThat(formular.locator("textarea")).hasValue("Zeile 1\nZeile 2");
            pruefeKeinSeitlichesScrollen(seite, sprache + " gespeichert");
        }
    }

    /** Ausgeblendet nur, wenn alles abgesagt ist; reines CSS, darum auch ohne JavaScript. */
    @Test
    void personenzahlVerschwindetWennAllesAbgesagtIst() {
        Page seite = chromium.handy(o -> o.setJavaScriptEnabled(false));
        meldeGastAn(seite, "Anna", Rolle.APERO, Rolle.HOCHZEIT);
        Locator personen = seite.locator(".gast-rueckmeldung select");
        assertThat(personen).isVisible();
        assertThat(personen).hasValue("");
        waehle(seite, "APERO", "nein");
        assertThat(personen).isVisible();
        waehle(seite, "HOCHZEIT", "nein");
        assertThat(personen).isHidden();
        waehle(seite, "HOCHZEIT", "ja");
        assertThat(personen).isVisible();
        waehle(seite, "HOCHZEIT", "nein");
        seite.locator(".gast-rueckmeldung button").tap();
        assertThat(seite.locator(".gast-meldung--ok")).isVisible();
        assertThat(personen).isHidden();
    }

    /** Die Frist laeuft bei offenem Formular ab (Story 5.3); auch ein langes Wort ragt danach nicht hinaus. */
    @Test
    void amHandyGesperrtNachDemAnmeldeschlussInAllenSprachen() {
        Testdaten.ohneAnmeldeschluss(jdbc);
        alsAdmin(() -> anmeldeschluss.setzen(LocalDate.of(2027, 7, 31), 0, true));
        for (Sprache sprache : Sprache.values()) {
            Page seite = chromium.handy(o -> o.setReducedMotion(ReducedMotion.REDUCE));
            meldeGastAn(seite, "Anna", Rolle.APERO, Rolle.HOCHZEIT, Rolle.FERIEN);
            seite.navigate(basis() + "/?lang=" + sprache.code());
            waehle(seite, "APERO", "ja");
            waehle(seite, "HOCHZEIT", "nein");
            waehle(seite, "FERIEN", "ja");
            seite.locator(".gast-rueckmeldung select").selectOption("3");
            String bemerkung = "Zeile 1\n" + "Donaudampfschifffahrt".repeat(10);
            seite.locator(".gast-rueckmeldung textarea").fill(bemerkung);
            seite.locator(".gast-rueckmeldung button").tap();
            assertThat(seite.locator(".gast-meldung--ok")).isVisible();

            seite.locator(".gast-rueckmeldung textarea").fill("zu spät");
            uhr.stelle(Instant.parse("2027-07-31T22:00:00Z"));
            seite.locator(".gast-rueckmeldung button").tap();

            assertThat(seite).hasURL(basis() + "/#rueckmeldung");
            assertThat(seite.locator(".gast-rueckmeldung")).hasCount(0);
            Locator hinweis = seite.locator(".gast-meldung--hinweis");
            assertThat(hinweis).isInViewport();
            assertThat(hinweis).hasCSS("border-top-style", "dashed");
            assertThat(hinweis.locator("span")).hasCount(2);
            assertThat(seite.locator(".gast-angaben .gast-antwort--ja")).hasCount(2);
            assertThat(seite.locator(".gast-angaben .gast-antwort--nein")).hasCount(1);
            assertThat(seite.locator(".gast-angaben__bemerkung").innerText()).isEqualTo(bemerkung);
            assertThat(seite.locator(".gast-info__antworten")).hasCount(0);
            pruefeKeinSeitlichesScrollen(seite, sprache + " gesperrt");

            seite.reload();
            assertThat(hinweis.locator("span")).hasCount(1);
        }
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM rueckmeldung WHERE bemerkung = 'zu spät'",
                Integer.class)).isZero();
    }

    private static void waehle(Page seite, String anlass, String wahl) {
        seite.locator("label:has(input[name='antworten[" + anlass + "]'][value=" + wahl + "])").tap();
    }

    /** Neuer Tab, ohne Herkunftsseite; die Startseite bleibt offen. Der Kartendienst wird im Test nicht aufgerufen. */
    @Test
    void karteOeffnetInNeuemTabOhneHerkunft() {
        Page seite = meldeAn(desktop(800));
        List<String> herkunft = new ArrayList<>();
        seite.context().route(Pattern.compile("^https://www\\.google\\.com/.*"), route -> {
            herkunft.add(route.request().headers().getOrDefault("referer", ""));
            route.fulfill(new Route.FulfillOptions().setContentType("text/html").setBody("<title>Karte</title>"));
        });
        Page karte = seite.context().waitForPage(() -> seite.locator("#hochzeit .gast-knopf[target=_blank]").click());

        assertThat(karte).hasTitle("Karte");
        assertThat(karte).hasURL("https://www.google.com/maps/search/?api=1&query=Trinkhalle+Matten+bei+Interlaken");
        assertThat(herkunft).containsExactly("");
        assertThat(seite).hasURL(basis() + "/");
    }

    /** Auch mit allen Sektionen und durchgescrollt kommt alles von der eigenen Adresse. */
    @Test
    void fotosDerAnlaesseLadenBeimScrollenUndNichtsVonDritten() {
        Page seite = desktop(800);
        List<String> adressen = new ArrayList<>();
        seite.onRequest(anfrage -> adressen.add(anfrage.url()));
        meldeAn(seite);
        for (String anlass : List.of("apero", "hochzeit", "ferien")) {
            scrolleZu(seite, anlass, 0);
            seite.waitForFunction("id => document.querySelector('#' + id + ' .gast-anlass__foto').naturalWidth === 1200",
                    anlass);
        }
        assertThat(adressen).allMatch(u -> u.startsWith(basis()));
    }

    /** Mit Login bleibt die Marke in der Navigation, und der Startteil fuellt genau den Rest des Fensters. */
    @Test
    void amDesktopMitLoginMarkeSichtbarUndStartteilFuelltDenRest() {
        Page seite = meldeAn(desktop(800));

        assertThat(seite.locator(".gast-navigation .gast-marke")).isVisible();
        assertThat(hoehe(seite, ".gast-start")).isEqualTo(800 - hoehe(seite, ".gast-navigation"));
    }

    @Test
    void grossesFotoNurAmDesktopKleinesAuchAufGrossenHandysQuer() {
        assertThat(geladenesFoto(desktop(900)))
                .containsPattern("/img/jana-claudio-[0-9a-f]{32}\\.jpg$");
        assertThat(geladenesFoto(chromium.handy(o -> o.setViewportSize(932, 430))))
                .contains("/img/jana-claudio-klein-");
    }

    // -------------------------------------------------------------------- Budget

    @Test
    void ersterAufrufBleibtImBudget() {
        uhr.stelle(ZIEL.minus(Duration.ofDays(9)));
        Page seite = chromium.handy();
        List<Request> anfragen = new ArrayList<>();
        seite.onRequestFinished(anfragen::add);
        seite.navigate(basis() + "/");
        seite.waitForLoadState(LoadState.NETWORKIDLE);

        long summe = 0;
        StringBuilder liste = new StringBuilder();
        for (Request anfrage : anfragen) {
            Sizes groesse = anfrage.sizes();
            long bytes = groesse.responseHeadersSize + groesse.responseBodySize;
            summe += bytes;
            liste.append('\n').append(bytes).append(' ').append(anfrage.url());
        }
        assertThat(anfragen).extracting(Request::url)
                .anyMatch(u -> u.contains("/img/jana-claudio-klein-"))
                .anyMatch(u -> u.contains("/css/guest-"))
                .anyMatch(u -> u.contains(".woff2"))
                .noneMatch(u -> Pattern.compile("/img/jana-claudio-[0-9a-f]{32}").matcher(u).find())
                .allMatch(u -> u.startsWith(basis()));
        assertThat(summe).as("Bytes beim ersten Aufruf:" + liste).isBetween(100_000L, BUDGET);
    }

    // -------------------------------------------------------------------- Hilfen

    private String basis() {
        return "http://127.0.0.1:" + port + "/produktion";
    }

    private Page startseite(Page seite, Instant jetzt) {
        uhr.stelle(jetzt);
        Chromium.stelleUhr(seite, jetzt);
        seite.navigate(basis() + "/");
        return seite;
    }

    private static Locator kachel(Page seite, String einheit) {
        return seite.locator("[data-einheit=" + einheit + "]");
    }

    private static Locator fertig(Page seite) {
        return seite.locator("p.gast-countdown-fertig");
    }

    private static void pruefeKacheln(Page seite, String tage, String stunden, String minuten, String sekunden) {
        assertThat(seite.locator(".gast-countdown__zahl"))
                .hasText(new String[] {tage, stunden, minuten, sekunden});
    }

    private Page desktop(int hoehe) {
        return chromium.handy(o -> o.setViewportSize(1280, hoehe).setIsMobile(false).setHasTouch(false));
    }

    private static double hoehe(Page seite, String auswahl) {
        return ((Number) seite.locator(auswahl).evaluate("e => e.getBoundingClientRect().height")).doubleValue();
    }

    private String geladenesFoto(Page seite) {
        startseite(seite, ZIEL.minus(Duration.ofDays(9)));
        return (String) seite.locator(".gast-start__foto img").evaluate("e => e.currentSrc");
    }

    /** Der Admin sieht alle Bereiche und die ganze Navigation; am Handy ist das Menue zu. */
    private Page angemeldet(Page seite) {
        meldeAn(seite);
        assertThat(menue(seite)).isHidden();
        return seite;
    }

    private Page meldeAn(Page seite) {
        uhr.stelle(ZIEL.minus(Duration.ofDays(9)));
        Chromium.anmelden(seite, basis(), Testdaten.ADMIN_EMAIL, Testdaten.ADMIN_PASSWORT);
        assertThat(seite).hasURL(basis() + "/admin");
        seite.navigate(basis() + "/");
        return seite;
    }

    /** Meldet einen neuen Gast an; andere Gaeste werden vorher geloescht. */
    private void meldeGastAn(Page seite, String vorname, Rolle... rollen) {
        uhr.stelle(ZIEL.minus(Duration.ofDays(9)));
        Testdaten.leereGaeste(jdbc);
        alsAdmin(() -> gaeste.erfassen(new GastDaten("Muster", vorname, GAST_EMAIL, Set.of(rollen), Sprache.DE)));
        jdbc.update("UPDATE konto SET passwort_hash = ? WHERE email = ?", passwortEncoder.encode(GAST_PASSWORT),
                GAST_EMAIL);
        Chromium.anmelden(seite, basis(), GAST_EMAIL, GAST_PASSWORT);
        assertThat(seite).hasURL(basis() + "/");
    }

    private static void alsAdmin(Runnable aktion) {
        SecurityContextHolder.getContext().setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                Testdaten.ADMIN_EMAIL, null, AuthorityUtils.createAuthorityList("ROLE_ADMINISTRATOR")));
        try {
            aktion.run();
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    /** Genau dieser Navigationspunkt traegt {@code aria-current}, mit {@code null} keiner. */
    private static void pruefeMarkiert(Page seite, String anker) {
        Locator markiert = menue(seite).locator("[aria-current]");
        if (anker == null) {
            assertThat(markiert).hasCount(0);
        } else {
            assertThat(markiert).hasCount(1);
            assertThat(markiert).hasAttribute("href", "#" + anker);
            assertThat(markiert).hasAttribute("aria-current", "location");
        }
    }

    /** Scrollt wie von Hand (ohne Sprungziel), bis die Sektion {@code abstand} px unter der Navigation steht. */
    private static void scrolleZu(Page seite, String anker, int abstand) {
        seite.evaluate("([id, abstand]) => window.scrollTo({behavior: 'instant', top: window.scrollY - abstand"
                + " + document.getElementById(id).getBoundingClientRect().top"
                + " - document.querySelector('.gast-navigation').offsetHeight})", List.of(anker, abstand));
    }

    private static void warteAufSeitenende(Page seite) {
        seite.waitForFunction("() => window.scrollY + window.innerHeight >= document.documentElement.scrollHeight - 2");
    }

    private static void scrolleAnsEnde(Page seite) {
        seite.evaluate("() => window.scrollTo({behavior: 'instant', top: document.documentElement.scrollHeight})");
    }

    /** {@code html} schneidet Ueberlauf ab (overflow-x: clip), darum zaehlt die Breite des Inhalts. */
    private static void pruefeKeinSeitlichesScrollen(Page seite, String fall) {
        assertThat(seite.evaluate("""
                () => [...document.querySelectorAll('.gast-navigation > *, main *, .gast-fuss *')]
                    .filter(e => !e.closest('.gast-start__foto'))
                    .filter(e => e.getBoundingClientRect().right > document.documentElement.clientWidth + 0.5)
                    .map(e => e.className || e.tagName).join()""")).as(fall + ": ragt rechts hinaus").isEqualTo("");
        assertThat(seite.evaluate("() => document.documentElement.scrollWidth <= document.documentElement.clientWidth"))
                .as(fall + ": seitliches Scrollen").isEqualTo(true);
    }

    private static Locator menue(Page seite) {
        return seite.locator("#gast-menue");
    }

    private static Locator knopf(Page seite) {
        return seite.locator(".gast-navigation__knopf");
    }

    private static void oeffneMenue(Page seite) {
        knopf(seite).tap();
        assertThat(menue(seite)).hasClass(Pattern.compile("(^| )collapse( .*)? show( |$)"));
    }

    private static void pruefeGeschlossen(Page seite) {
        assertThat(menue(seite)).isHidden();
        assertThat(knopf(seite)).hasAttribute("aria-expanded", "false");
    }
}
