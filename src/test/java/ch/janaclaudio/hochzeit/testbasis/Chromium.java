package ch.janaclaudio.hochzeit.testbasis;

import static org.assertj.core.api.Assertions.assertThat;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.Clock;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import com.microsoft.playwright.options.AriaRole;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Headless Chromium fuer Browser-Tests der eigenen Skripte (Story 4.1), eine Instanz pro Testklasse. Nicht
 * threadsicher (Playwright). {@code ./mvnw verify} installiert Chromium vorher (pom.xml); aus der IDE einmalig
 * {@code ./mvnw test-compile exec:exec@chromium-installieren}. Der Browser startet bewusst nie selbst einen Download.
 */
public final class Chromium implements AutoCloseable {

    private final Playwright playwright;
    private final Browser browser;
    private final List<BrowserContext> offen = new ArrayList<>();
    private final List<String> fehler = new ArrayList<>();

    public Chromium() {
        playwright = Playwright.create(new Playwright.CreateOptions()
                .setEnv(Map.of("PLAYWRIGHT_SKIP_BROWSER_DOWNLOAD", "1")));
        try {
            browser = playwright.chromium().launch();
        } catch (RuntimeException e) {
            playwright.close();
            throw e;
        }
    }

    /** Neue Seite im eigenen Kontext (eigene Cookies), Handy-Format 390 x 844 mit Touch, Sprache Deutsch. */
    public Page handy(Consumer<Browser.NewContextOptions> weitere) {
        Browser.NewContextOptions optionen = new Browser.NewContextOptions()
                .setViewportSize(390, 844).setIsMobile(true).setHasTouch(true).setLocale("de-CH");
        weitere.accept(optionen);
        BrowserContext kontext = browser.newContext(optionen);
        kontext.setDefaultTimeout(10_000);
        offen.add(kontext);
        // Fehler im Skript, auch Verstoesse gegen die CSP; bewusst ausgeloeste HTTP-Fehler zaehlen nicht.
        kontext.onWebError(e -> fehler.add(e.error()));
        kontext.onConsoleMessage(m -> {
            if ("error".equals(m.type()) && !m.text().startsWith("Failed to load resource")) {
                fehler.add(m.text());
            }
        });
        return kontext.newPage();
    }

    public Page handy() {
        return handy(optionen -> { });
    }

    /** Haelt die Uhr der Seite an; danach laeuft sie nur mit {@link Page#clock()}{@code .runFor(...)}. Vor dem Laden. */
    public static void stelleUhr(Page seite, Instant zeitpunkt) {
        seite.clock().install(new Clock.InstallOptions().setTime(zeitpunkt.toEpochMilli() - 1));
        seite.clock().pauseAt(zeitpunkt.toEpochMilli());
    }

    /** Meldet ueber das Login-Formular an; {@code basis} ist Host mit Kontextpfad. */
    public static void anmelden(Page seite, String basis, String email, String passwort) {
        seite.navigate(basis + "/login");
        seite.locator("input[name=email]").fill(email);
        seite.locator("input[name=passwort]").fill(passwort);
        seite.getByRole(AriaRole.MAIN).locator("button[type=submit]").click();
    }

    /** Schliesst alle Kontexte und prueft, dass kein Skriptfehler auftrat; nach jedem Test. */
    public void schliesseSeiten() {
        offen.forEach(BrowserContext::close);
        offen.clear();
        List<String> gefunden = List.copyOf(fehler);
        fehler.clear();
        assertThat(gefunden).as("Fehler in der Browser-Konsole").isEmpty();
    }

    @Override
    public void close() {
        playwright.close();
    }
}
