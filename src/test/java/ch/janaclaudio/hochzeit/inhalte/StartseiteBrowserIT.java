package ch.janaclaudio.hochzeit.inhalte;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.assertj.core.api.Assertions.assertThat;

import ch.janaclaudio.hochzeit.common.Bereich;
import ch.janaclaudio.hochzeit.testbasis.Chromium;
import ch.janaclaudio.hochzeit.testbasis.MariaDbKontext;
import ch.janaclaudio.hochzeit.testbasis.Testdaten;
import ch.janaclaudio.hochzeit.testbasis.UhrKontext;
import ch.janaclaudio.hochzeit.testbasis.UhrKontext.StellbareUhr;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Request;
import com.microsoft.playwright.options.LoadState;
import com.microsoft.playwright.options.ReducedMotion;
import com.microsoft.playwright.options.Sizes;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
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

/**
 * Startseite im echten Browser bei 390 px (Story 4.1): {@code js/countdown.js}, {@code js/gast-navigation.js} und
 * das Gewicht des ersten Aufrufs. Die Uhren von Server und Browser stehen auf demselben Zeitpunkt.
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

    private static Chromium chromium;

    @Value("${local.server.port}")
    private int port;

    @Autowired
    private StellbareUhr uhr;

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

    // ---------------------------------------------------------------- Navigation

    @Test
    void tippenAufBereichSchliesstDasMenueUndZeigtDieSektion() {
        Page seite = angemeldet(chromium.handy());
        for (Bereich bereich : Bereich.values()) {
            oeffneMenue(seite);
            menue(seite).locator("a[href='#" + bereich.pfad() + "']").tap();

            pruefeGeschlossen(seite);
            assertThat(seite).hasURL(basis() + "/#" + bereich.pfad());
            Locator titel = seite.locator("#" + bereich.pfad() + "-titel");
            assertThat(titel).isInViewport();
            double unterkante = seite.locator(".gast-navigation").evaluate("e => e.getBoundingClientRect().bottom")
                    instanceof Number n ? n.doubleValue() : 0;
            assertThat(unterkante).as("Navigation klebt oben").isBetween(60.0, 80.0);
            assertThat(titel.boundingBox().y).as(bereich + " nicht verdeckt").isGreaterThanOrEqualTo(unterkante);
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

    // -------------------------------------------------------------- Desktop und quer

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
