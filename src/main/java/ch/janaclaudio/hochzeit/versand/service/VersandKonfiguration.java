package ch.janaclaudio.hochzeit.versand.service;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Scheduler fuer die Outbox und Versand-Einstellungen unter {@code app.*}. */
@Configuration(proxyBeanMethods = false)
@EnableScheduling
@EnableConfigurationProperties(VersandEigenschaften.class)
class VersandKonfiguration {
}
