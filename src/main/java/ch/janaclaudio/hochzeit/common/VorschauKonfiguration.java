package ch.janaclaudio.hochzeit.common;

import jakarta.servlet.DispatcherType;
import java.time.Clock;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.security.autoconfigure.web.servlet.SecurityFilterProperties;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Filter vor Spring Security: Security-Header (immer) und Vorschau-Gate (nur bei
 * {@code vorschau.aktiv=true}). Reihenfolge: {@code ForwardedHeaderFilter} (hoechste Prioritaet)
 * → Header → Gate → {@code springSecurityFilterChain}.
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(VorschauEigenschaften.class)
public class VorschauKonfiguration {

    static final int ORDER_HEADER = SecurityFilterProperties.DEFAULT_FILTER_ORDER - 20;
    static final int ORDER_GATE = SecurityFilterProperties.DEFAULT_FILTER_ORDER - 10;

    @Bean
    FilterRegistrationBean<SicherheitsHeaderFilter> sicherheitsHeaderFilter() {
        FilterRegistrationBean<SicherheitsHeaderFilter> registrierung =
                new FilterRegistrationBean<>(new SicherheitsHeaderFilter());
        registrierung.setOrder(ORDER_HEADER);
        registrierung.setDispatcherTypes(DispatcherType.REQUEST, DispatcherType.ERROR, DispatcherType.FORWARD,
                DispatcherType.ASYNC);
        return registrierung;
    }

    @Bean
    VorschauSperre vorschauSperre(Clock uhr) {
        return new VorschauSperre(uhr);
    }

    /** Nur bei aktivem Gate; prueft beim Start Passwort und Schluessel. */
    @Bean
    @ConditionalOnBooleanProperty("vorschau.aktiv")
    VorschauCookie vorschauCookie(VorschauEigenschaften eigenschaften) {
        eigenschaften.pruefe();
        return new VorschauCookie(eigenschaften.schluesselBytes(), eigenschaften.passwort());
    }

    @Bean
    @ConditionalOnBooleanProperty("vorschau.aktiv")
    FilterRegistrationBean<VorschauFilter> vorschauFilter(VorschauCookie cookie, Clock uhr,
            @Value("${server.servlet.context-path:}") String kontextpfad) {
        FilterRegistrationBean<VorschauFilter> registrierung = new FilterRegistrationBean<>(
                new VorschauFilter(cookie, uhr, SprachKonfiguration.cookiePfad(kontextpfad)));
        registrierung.setOrder(ORDER_GATE);
        registrierung.setDispatcherTypes(DispatcherType.REQUEST);
        return registrierung;
    }
}
