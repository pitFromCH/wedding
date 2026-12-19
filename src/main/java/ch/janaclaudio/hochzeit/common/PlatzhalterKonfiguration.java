package ch.janaclaudio.hochzeit.common;

import java.util.Arrays;
import org.apache.catalina.Context;
import org.apache.catalina.Host;
import org.apache.catalina.startup.Tomcat;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.tomcat.TomcatConnectorCustomizer;
import org.springframework.boot.tomcat.TomcatContextCustomizer;
import org.springframework.boot.tomcat.TomcatProtocolHandlerCustomizer;
import org.springframework.boot.tomcat.TomcatServerCustomizer;
import org.springframework.boot.tomcat.TomcatWebServer;
import org.springframework.boot.tomcat.servlet.TomcatServletWebServerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Condition;
import org.springframework.context.annotation.ConditionContext;
import org.springframework.context.annotation.Conditional;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.type.AnnotatedTypeMetadata;

/**
 * Platzhalter unter {@code /} in der App (Story 1.6, FR-45): Ist der Kontextpfad nicht {@code /}
 * (Vorschau-Betrieb mit {@code /produktion}), bekommt der eingebettete Tomcat einen zweiten, rein
 * statischen Kontext auf {@code /} mit dem {@link PlatzhalterServlet}. Ohne Spring, Gate, Session
 * und Cookies; TLS gilt ueber denselben Connector. Mit Kontextpfad {@code /} (Go-live) existiert
 * diese Konfiguration nicht, und die App bedient alles.
 *
 * <p>Ersetzt dazu die Tomcat-Factory der Auto-Konfiguration durch einen Subtyp und uebernimmt
 * deren Tomcat-Customizer-Beans. Port, SSL-Bundle ({@link TlsKonfiguration}), Kontextpfad und
 * Session-Cookie setzen weiter die {@code WebServerFactoryCustomizer} von Spring Boot. Der
 * Management-Server (eigener Port) nutzt dieselbe Factory-Klasse, belegt {@code /} aber selbst und
 * bleibt darum ohne Platzhalter.
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@Conditional(PlatzhalterKonfiguration.KontextpfadNichtWurzel.class)
public class PlatzhalterKonfiguration {

    static final String KONTEXTPFAD = "server.servlet.context-path";
    static final String SERVLET = "platzhalter";

    @Bean
    TomcatServletWebServerFactory platzhalterTomcat(ObjectProvider<TomcatConnectorCustomizer> connector,
            ObjectProvider<TomcatContextCustomizer> kontext, ObjectProvider<TomcatProtocolHandlerCustomizer<?>> protokoll,
            ObjectProvider<TomcatServerCustomizer> server) {
        pruefeIndex(PlatzhalterKonfiguration.class.getClassLoader());
        TomcatServletWebServerFactory factory = new MitPlatzhalter();
        factory.getConnectorCustomizers().addAll(connector.orderedStream().toList());
        factory.getContextCustomizers().addAll(kontext.orderedStream().toList());
        factory.getProtocolHandlerCustomizers().addAll(protokoll.orderedStream().toList());
        factory.getServerCustomizers().addAll(server.orderedStream().toList());
        return factory;
    }

    /**
     * Bricht den Start ab, wenn {@code classpath:platzhalter/index.html} fehlt (z. B. Build ohne
     * {@code platzhalter/}), statt erst bei jeder Anfrage mit 500 zu scheitern.
     */
    static void pruefeIndex(ClassLoader quelle) {
        String index = PlatzhalterServlet.ORDNER + PlatzhalterServlet.INDEX;
        if (quelle.getResource(index) == null) {
            throw new IllegalStateException("Kontextpfad ist nicht /, aber classpath:" + index
                    + " fehlt (platzhalter/ im Build pruefen: pom.xml, Dockerfile, .dockerignore)");
        }
    }

    /** Wahr, wenn {@code server.servlet.context-path} gesetzt und nicht {@code /} ist. */
    static boolean brauchtPlatzhalter(String kontextpfad) {
        if (kontextpfad == null) {
            return false;
        }
        String pfad = kontextpfad.strip();
        while (pfad.endsWith("/")) {
            pfad = pfad.substring(0, pfad.length() - 1);
        }
        return !pfad.isEmpty();
    }

    static class KontextpfadNichtWurzel implements Condition {

        @Override
        public boolean matches(ConditionContext kontext, AnnotatedTypeMetadata metadaten) {
            return brauchtPlatzhalter(kontext.getEnvironment().getProperty(KONTEXTPFAD));
        }
    }

    /** Tomcat-Factory, die neben dem App-Kontext den Platzhalter-Kontext auf {@code /} anlegt. */
    static class MitPlatzhalter extends TomcatServletWebServerFactory {

        /**
         * Legt den Platzhalter nur an, wenn {@code /} noch frei ist. Spring Boot baut die Factory
         * des Management-Servers aus derselben Klasse; dort liegt der Kontext selbst auf {@code /}.
         */
        @Override
        protected TomcatWebServer getTomcatWebServer(Tomcat tomcat) {
            Host host = tomcat.getHost();
            if (!wurzelBelegt(host)) {
                platzhalterKontext(tomcat, host);
            }
            return super.getTomcatWebServer(tomcat);
        }

        static boolean wurzelBelegt(Host host) {
            return Arrays.stream(host.findChildren())
                    .anyMatch(kind -> kind instanceof Context kontext && kontext.getPath().isEmpty());
        }

        static Context platzhalterKontext(Tomcat tomcat, Host host) {
            Context kontext = tomcat.addContext(host, "", null);
            kontext.setParentClassLoader(PlatzhalterKonfiguration.class.getClassLoader());
            kontext.setCookies(false);
            Tomcat.addServlet(kontext, SERVLET, new PlatzhalterServlet());
            kontext.addServletMappingDecoded("/", SERVLET);
            return kontext;
        }
    }
}
