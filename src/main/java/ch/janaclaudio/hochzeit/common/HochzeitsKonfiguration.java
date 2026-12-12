package ch.janaclaudio.hochzeit.common;

import java.time.Clock;
import java.time.LocalDateTime;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Uhr ({@link Clock} in {@link HochzeitsZiel#ZONE}, in Tests ersetzbar) und Countdown-Ziel aus
 * {@code hochzeit.ziel} (Ortszeit Zuerich, Vorgabe {@code 2027-08-07T00:00}).
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(HochzeitsKonfiguration.Eigenschaften.class)
public class HochzeitsKonfiguration {

    /** Werte unter {@code hochzeit.*}. */
    @ConfigurationProperties("hochzeit")
    public record Eigenschaften(@DefaultValue("2027-08-07T00:00") LocalDateTime ziel) {
    }

    @Bean
    Clock uhr() {
        return Clock.system(HochzeitsZiel.ZONE);
    }

    @Bean
    HochzeitsZiel hochzeitsZiel(Eigenschaften eigenschaften, Clock uhr) {
        return new HochzeitsZiel(eigenschaften.ziel(), uhr);
    }
}
