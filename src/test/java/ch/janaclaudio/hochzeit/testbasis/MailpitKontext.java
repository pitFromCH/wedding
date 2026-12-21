package ch.janaclaudio.hochzeit.testbasis;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.DynamicPropertyRegistrar;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;

/**
 * Mailpit per Testcontainers fuer {@code @Import(MailpitKontext.class)} (ab Story 3.1): SMTP auf 1025
 * (setzt {@code spring.mail.host/port}), HTTP-API auf 8025 ueber {@link Mailpit}.
 */
@TestConfiguration(proxyBeanMethods = false)
public class MailpitKontext {

    static final int SMTP = 1025;
    static final int HTTP = 8025;

    @Bean
    GenericContainer<?> mailpitContainer() {
        return new GenericContainer<>("axllent/mailpit:v1.34")
                .withExposedPorts(SMTP, HTTP)
                .waitingFor(Wait.forHttp("/livez").forPort(HTTP));
    }

    @Bean
    DynamicPropertyRegistrar mailpitEigenschaften(GenericContainer<?> mailpitContainer) {
        return register -> {
            register.add("spring.mail.host", mailpitContainer::getHost);
            register.add("spring.mail.port", () -> mailpitContainer.getMappedPort(SMTP));
        };
    }

    @Bean
    Mailpit mailpit(GenericContainer<?> mailpitContainer) {
        return new Mailpit("http://" + mailpitContainer.getHost() + ":" + mailpitContainer.getMappedPort(HTTP));
    }
}
