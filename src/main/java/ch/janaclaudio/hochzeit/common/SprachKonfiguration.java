package ch.janaclaudio.hochzeit.common;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.i18n.LocaleContext;
import org.springframework.context.i18n.SimpleLocaleContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.util.StringUtils;
import org.springframework.web.servlet.DispatcherServlet;
import org.springframework.web.servlet.LocaleResolver;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.i18n.CookieLocaleResolver;
import org.springframework.web.servlet.i18n.LocaleChangeInterceptor;
import org.springframework.web.servlet.support.RequestContextUtils;
import org.springframework.web.util.WebUtils;

/**
 * Sprachwahl: Parameter {@code lang} (Umschalter) vor Cookie {@code sprache} vor
 * {@code Accept-Language} vor DE. Ohne eigene Wahl merkt sich die Anmeldung die Profilsprache des
 * Kontos im Cookie (AR-23). Nur {@link Sprache} ist zulaessig; andere Werte werden
 * still ignoriert (kein 500).
 */
@Configuration(proxyBeanMethods = false)
public class SprachKonfiguration implements WebMvcConfigurer {

    static final String COOKIE = "sprache";
    static final String PARAMETER = "lang";
    static final Duration COOKIE_DAUER = Duration.ofDays(365);

    private final String cookiePfad;

    SprachKonfiguration(@Value("${server.servlet.context-path:}") String kontextpfad) {
        this.cookiePfad = cookiePfad(kontextpfad);
    }

    /** Cookie gilt nur unter dem Kontextpfad (z. B. {@code /produktion}), sonst unter {@code /}. */
    static String cookiePfad(String kontextpfad) {
        if (!StringUtils.hasText(kontextpfad) || "/".equals(kontextpfad.trim())) {
            return "/";
        }
        String pfad = kontextpfad.trim();
        pfad = pfad.startsWith("/") ? pfad : "/" + pfad;
        return pfad.endsWith("/") ? pfad.substring(0, pfad.length() - 1) : pfad;
    }

    @Bean(name = DispatcherServlet.LOCALE_RESOLVER_BEAN_NAME)
    LocaleResolver localeResolver() {
        CookieLocaleResolver resolver = new SprachCookieResolver();
        resolver.setCookieMaxAge(COOKIE_DAUER);
        resolver.setCookiePath(cookiePfad);
        resolver.setCookieHttpOnly(true);
        resolver.setCookieSameSite("Lax");
        // Ungueltige Cookies wie fehlende behandeln statt mit 500 abzubrechen.
        resolver.setRejectInvalidCookies(false);
        resolver.setDefaultLocaleFunction(SprachKonfiguration::browserSprache);
        return resolver;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        LocaleChangeInterceptor wechsel = new SprachWechsel();
        wechsel.setParamName(PARAMETER);
        wechsel.setIgnoreInvalidLocale(true);
        // Die Vorschau-Seite ist nur DE: ?lang= setzt dort kein Cookie.
        registry.addInterceptor(wechsel).excludePathPatterns(VorschauFilter.PFAD);
    }

    /**
     * Rendert diese Anfrage in {@code sprache}, ohne Cookie zu setzen, aber nur wenn kein gueltiges
     * {@code ?lang=} gewaehlt ist (z. B. die Profilsprache auf der Link-Seite). Muss vor dem Rendern
     * aufgerufen werden; das Modellattribut {@code sprache} setzt der Aufrufer selbst.
     *
     * @return die Sprache, in der die Seite erscheint
     */
    public static Sprache zeigeInSprache(HttpServletRequest request, Sprache sprache) {
        Locale gewaehlt = unterstuetzt(request.getParameter(PARAMETER));
        if (gewaehlt != null) {
            return Sprache.von(gewaehlt).orElse(Sprache.STANDARD);
        }
        // Der CookieLocaleResolver liest die Sprache aus diesem Attribut, sobald es gesetzt ist.
        request.setAttribute(CookieLocaleResolver.LOCALE_REQUEST_ATTRIBUTE_NAME, sprache.locale());
        return sprache;
    }

    /** Merkt {@code sprache} im Cookie wie der Umschalter (z. B. die Sprache der eingeloesten Link-Seite). */
    public static void merke(HttpServletRequest request, HttpServletResponse response, Sprache sprache) {
        RequestContextUtils.getLocaleResolver(request).setLocale(request, response, sprache.locale());
    }

    /** {@code true}, wenn der Browser ein Cookie mit einer unterstuetzten Sprache schickt. */
    static boolean hatGewaehlt(HttpServletRequest request) {
        Cookie cookie = WebUtils.getCookie(request, COOKIE);
        return cookie != null && unterstuetzt(cookie.getValue()) != null;
    }

    /** Erste unterstuetzte Sprache aus {@code Accept-Language}, sonst DE. */
    static Locale browserSprache(HttpServletRequest request) {
        return browserSprache(request.getHeader(HttpHeaders.ACCEPT_LANGUAGE));
    }

    /**
     * Wertet den Header selbst aus: {@code request.getLocales()} liefert bei fehlendem, leerem,
     * {@code *} oder unparsebarem Header die Systemsprache des Servers, die nie gelten soll.
     */
    static Locale browserSprache(String acceptLanguage) {
        if (!StringUtils.hasText(acceptLanguage)) {
            return Sprache.STANDARD.locale();
        }
        List<Locale.LanguageRange> bereiche;
        try {
            bereiche = Locale.LanguageRange.parse(acceptLanguage);
        } catch (IllegalArgumentException e) {
            return Sprache.STANDARD.locale();
        }
        // parse() sortiert bereits nach Gewichtung (q) absteigend.
        for (Locale.LanguageRange bereich : bereiche) {
            if (bereich.getWeight() <= 0 || bereich.getRange().startsWith("*")) {
                continue;
            }
            Optional<Sprache> sprache = Sprache.von(Locale.forLanguageTag(bereich.getRange()));
            if (sprache.isPresent()) {
                return sprache.get().locale();
            }
        }
        return Sprache.STANDARD.locale();
    }

    /** Wandelt einen Wert in eine unterstuetzte Locale; {@code null} bei allem anderen. */
    static Locale unterstuetzt(String wert) {
        if (!StringUtils.hasText(wert)) {
            return null;
        }
        try {
            return Sprache.von(StringUtils.parseLocale(wert.trim())).map(Sprache::locale).orElse(null);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /**
     * Cookie mit unbekannter oder manipulierter Sprache gilt als nicht gesetzt. Die Vorschau-Seite
     * ist immer DE, unabhaengig von Cookie und Browser.
     */
    static class SprachCookieResolver extends CookieLocaleResolver {

        SprachCookieResolver() {
            super(COOKIE);
        }

        @Override
        public Locale resolveLocale(HttpServletRequest request) {
            return nurDeutsch(request) ? Sprache.STANDARD.locale() : super.resolveLocale(request);
        }

        @Override
        public LocaleContext resolveLocaleContext(HttpServletRequest request) {
            return nurDeutsch(request)
                    ? new SimpleLocaleContext(Sprache.STANDARD.locale())
                    : super.resolveLocaleContext(request);
        }

        private static boolean nurDeutsch(HttpServletRequest request) {
            return VorschauFilter.PFAD.equals(VorschauFilter.pfadInApp(request));
        }

        @Override
        protected Locale parseLocaleValue(String wert) {
            return unterstuetzt(wert);
        }
    }

    /** Ungueltiger {@code lang}-Wert: bisherige Sprache bleibt (Ausnahme wird ignoriert). */
    static class SprachWechsel extends LocaleChangeInterceptor {

        @Override
        protected Locale parseLocaleValue(String wert) {
            Locale locale = unterstuetzt(wert);
            if (locale == null) {
                throw new IllegalArgumentException("Nicht unterstuetzte Sprache");
            }
            return locale;
        }
    }
}
