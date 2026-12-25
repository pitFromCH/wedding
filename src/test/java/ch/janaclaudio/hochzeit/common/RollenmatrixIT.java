package ch.janaclaudio.hochzeit.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ch.janaclaudio.hochzeit.gaeste.service.GaesteVerwaltung;
import ch.janaclaudio.hochzeit.gaeste.service.GastDaten;
import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.security.access.hierarchicalroles.RoleHierarchy;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import org.testcontainers.mariadb.MariaDBContainer;

/**
 * Rollenmatrix (Story 1.4): jede Controller-Route der App mit anonym, eingeloggtem Gast ohne
 * Rolle und ADMINISTRATOR. Eine neue Route ohne Eintrag in {@link #ROUTEN} laesst den Test
 * fehlschlagen; spaetere Stories erweitern die Matrix.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(RollenmatrixIT.Datenbank.class)
class RollenmatrixIT {

    @TestConfiguration(proxyBeanMethods = false)
    static class Datenbank {

        @Bean
        @ServiceConnection
        MariaDBContainer datenbank() {
            return new MariaDBContainer("mariadb:10.11");
        }
    }

    /** Erwartung je Benutzer: anonym, Gast ohne Rolle, ADMINISTRATOR. */
    enum Zugriff {
        /** Fuer alle 200. */
        OEFFENTLICH,
        /** Anonym zum Login, Gast ohne Rolle 403, ADMINISTRATOR 200. */
        ADMINISTRATOR,
        /**
         * Schreibende Admin-Route (POST mit CSRF, leeres Formular): anonym zum Login, Gast ohne Rolle
         * 403, ADMINISTRATOR 2xx oder Redirect (Formular mit Fehlern bzw. Post/Redirect/Get).
         */
        ADMINISTRATOR_SCHREIBEND,
        /**
         * Lesende Admin-Route, die ohne Zustand in der Session weiterleitet (z. B. Import-Vorschau
         * ohne Vorschau): anonym zum Login, Gast ohne Rolle 403, ADMINISTRATOR 2xx oder Redirect.
         */
        ADMINISTRATOR_MIT_UMLEITUNG,
        /** Nur bei aktivem Vorschau-Gate vorhanden; hier (Gate aus) fuer alle 404. */
        NUR_MIT_GATE,
        /** Oeffentliche Link-Seite (Story 3.2), mit unbekanntem Token fuer alle 410. */
        LINK_OEFFENTLICH,
        /** Alte Adresse der Gaeste-Seite: anonym zum Login, Gast ohne Rolle und ADMINISTRATOR 302 auf {@code /}. */
        ALTE_ADRESSE,
        /**
         * Alte Adresse eines Bereichs (Story 3.3): anonym zum Login, Gast ohne Rolle 403, ADMINISTRATOR 302
         * zur Sektion der Startseite. Jeden Bereich mit jeder Rolle prueft {@link #jederBereichMitJederRolle()}.
         */
        BEREICH
    }

    /** Alle Routen der App als {@code METHODE pfad}. */
    static final Map<String, Zugriff> ROUTEN = new LinkedHashMap<>();

    static {
        ROUTEN.put("GET /", Zugriff.OEFFENTLICH);
        ROUTEN.put("GET /datenschutz", Zugriff.OEFFENTLICH);
        ROUTEN.put("GET /impressum", Zugriff.OEFFENTLICH);
        ROUTEN.put("GET /login", Zugriff.OEFFENTLICH);
        ROUTEN.put("GET /passwort-vergessen", Zugriff.OEFFENTLICH);
        // Leeres Formular: 200 mit Fehler am Feld.
        ROUTEN.put("POST /passwort-vergessen", Zugriff.OEFFENTLICH);
        ROUTEN.put("GET /link/{token}", Zugriff.LINK_OEFFENTLICH);
        ROUTEN.put("POST /link/{token}", Zugriff.LINK_OEFFENTLICH);
        ROUTEN.put("GET /gast", Zugriff.ALTE_ADRESSE);
        ROUTEN.put("GET /gast/{bereich}", Zugriff.BEREICH);
        ROUTEN.put("GET /gast/rueckmeldung", Zugriff.BEREICH);
        // Leeres Formular: Redirect zur Sektion mit Fehlern.
        ROUTEN.put("POST /gast/rueckmeldung", Zugriff.BEREICH);
        ROUTEN.put("GET /vorschau", Zugriff.NUR_MIT_GATE);
        ROUTEN.put("POST /vorschau", Zugriff.NUR_MIT_GATE);
        ROUTEN.put("GET /admin", Zugriff.ADMINISTRATOR);
        ROUTEN.put("GET /admin/gaeste", Zugriff.ADMINISTRATOR);
        ROUTEN.put("GET /admin/gaeste/neu", Zugriff.ADMINISTRATOR);
        ROUTEN.put("POST /admin/gaeste/neu", Zugriff.ADMINISTRATOR_SCHREIBEND);
        ROUTEN.put("GET /admin/gaeste/{id:[0-9]+}", Zugriff.ADMINISTRATOR);
        ROUTEN.put("POST /admin/gaeste/{id:[0-9]+}", Zugriff.ADMINISTRATOR_SCHREIBEND);
        ROUTEN.put("GET /admin/gaeste/{id:[0-9]+}/sperren", Zugriff.ADMINISTRATOR);
        ROUTEN.put("POST /admin/gaeste/{id:[0-9]+}/sperren", Zugriff.ADMINISTRATOR_SCHREIBEND);
        ROUTEN.put("GET /admin/gaeste/{id:[0-9]+}/reaktivieren", Zugriff.ADMINISTRATOR);
        ROUTEN.put("POST /admin/gaeste/{id:[0-9]+}/reaktivieren", Zugriff.ADMINISTRATOR_SCHREIBEND);
        ROUTEN.put("GET /admin/gaeste/{id:[0-9]+}/loeschen", Zugriff.ADMINISTRATOR);
        ROUTEN.put("POST /admin/gaeste/{id:[0-9]+}/loeschen", Zugriff.ADMINISTRATOR_SCHREIBEND);
        ROUTEN.put("POST /admin/gaeste/{id:[0-9]+}/link", Zugriff.ADMINISTRATOR_SCHREIBEND);
        ROUTEN.put("GET /admin/gaeste/import", Zugriff.ADMINISTRATOR);
        ROUTEN.put("POST /admin/gaeste/import", Zugriff.ADMINISTRATOR_SCHREIBEND);
        ROUTEN.put("GET /admin/gaeste/import/vorschau", Zugriff.ADMINISTRATOR_MIT_UMLEITUNG);
        ROUTEN.put("POST /admin/gaeste/import/uebernehmen", Zugriff.ADMINISTRATOR_SCHREIBEND);
        ROUTEN.put("GET /admin/gaeste/einladungen", Zugriff.ADMINISTRATOR);
        ROUTEN.put("POST /admin/gaeste/einladungen/testmail", Zugriff.ADMINISTRATOR_SCHREIBEND);
        ROUTEN.put("GET /admin/gaeste/einladungen/senden", Zugriff.ADMINISTRATOR_MIT_UMLEITUNG);
        ROUTEN.put("POST /admin/gaeste/einladungen/senden", Zugriff.ADMINISTRATOR_SCHREIBEND);
        ROUTEN.put("GET /admin/gaeste/neue-links", Zugriff.ADMINISTRATOR);
        ROUTEN.put("POST /admin/gaeste/neue-links/testmail", Zugriff.ADMINISTRATOR_SCHREIBEND);
        ROUTEN.put("GET /admin/gaeste/neue-links/senden", Zugriff.ADMINISTRATOR_MIT_UMLEITUNG);
        ROUTEN.put("POST /admin/gaeste/neue-links/senden", Zugriff.ADMINISTRATOR_SCHREIBEND);
        ROUTEN.put("GET /admin/versand", Zugriff.ADMINISTRATOR);
        ROUTEN.put("GET /admin/versand/{id:[0-9]+}/abbrechen", Zugriff.ADMINISTRATOR_MIT_UMLEITUNG);
        ROUTEN.put("POST /admin/versand/{id:[0-9]+}/abbrechen", Zugriff.ADMINISTRATOR_SCHREIBEND);
        ROUTEN.put("POST /admin/versand/auftrag/{id:[0-9]+}/erneut-senden", Zugriff.ADMINISTRATOR_SCHREIBEND);
        // /api/** verlangt nur eine Anmeldung, ADMINISTRATOR prueft der Service.
        ROUTEN.put("GET /api/versand/fortschritt", Zugriff.ADMINISTRATOR);
        ROUTEN.put("GET /admin/rueckmeldungen", Zugriff.ADMINISTRATOR);
        ROUTEN.put("GET /admin/wunschliste", Zugriff.ADMINISTRATOR);
        ROUTEN.put("GET /admin/fotos", Zugriff.ADMINISTRATOR);
        ROUTEN.put("GET /admin/rundmail", Zugriff.ADMINISTRATOR);
        ROUTEN.put("GET /admin/einstellungen", Zugriff.ADMINISTRATOR);
        ROUTEN.put("GET /admin/einstellungen/anmeldeschluss", Zugriff.ADMINISTRATOR_MIT_UMLEITUNG);
        ROUTEN.put("POST /admin/einstellungen/anmeldeschluss", Zugriff.ADMINISTRATOR_SCHREIBEND);
    }

    private static final String BASIS = "ch.janaclaudio.hochzeit";

    @Autowired
    private MockMvc mvc;

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    private RequestMappingHandlerMapping mappings;

    @Autowired
    private RoleHierarchy rollenHierarchie;

    @Autowired
    private GaesteVerwaltung gaeste;

    /** ID eines echten Haushalts fuer Routen mit {@code {id}}. */
    private static long gastId;

    /** Zaehler fuer Wegwerf-Gaeste (eindeutige E-Mail). */
    private static int wegwerfGaeste;

    @BeforeEach
    void echterGast() {
        if (gastId == 0) {
            gastId = neuerGast("anna@example.ch");
        }
    }

    /**
     * Legt einen Gast an. {@code POST .../loeschen} bekommt je Pruefung einen eigenen Wegwerf-Gast,
     * damit der geteilte {@link #gastId} fuer die uebrigen Routen erhalten bleibt.
     */
    private long neuerGast(String email) {
        SecurityContextHolder.getContext().setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                "admin@example.ch", null, AuthorityUtils.createAuthorityList("ROLE_ADMINISTRATOR")));
        try {
            return gaeste.erfassen(new GastDaten("Muster", "Anna", email, Set.of(Rolle.APERO), Sprache.DE)).id();
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    @Test
    void jedeRouteIstInDerMatrix() {
        assertThat(registrierteRouten()).containsExactlyInAnyOrderElementsOf(ROUTEN.keySet());
    }

    @Test
    void matrixAnonym() throws Exception {
        for (Map.Entry<String, Zugriff> route : ROUTEN.entrySet()) {
            var ergebnis = mvc.perform(anfrage(route.getKey()));
            switch (route.getValue()) {
                case OEFFENTLICH -> ergebnis.andExpect(status().isOk());
                case ADMINISTRATOR, ADMINISTRATOR_SCHREIBEND, ADMINISTRATOR_MIT_UMLEITUNG, ALTE_ADRESSE, BEREICH ->
                        ergebnis.andExpect(status().isFound()).andExpect(redirectedUrl("/login"));
                case NUR_MIT_GATE -> ergebnis.andExpect(status().isNotFound());
                case LINK_OEFFENTLICH -> ergebnis.andExpect(status().isGone());
            }
        }
    }

    @Test
    void matrixGastOhneRolle() throws Exception {
        for (Map.Entry<String, Zugriff> route : ROUTEN.entrySet()) {
            var ergebnis = mvc.perform(anfrage(route.getKey()).with(gastOhneRolle()));
            switch (route.getValue()) {
                case OEFFENTLICH -> ergebnis.andExpect(status().isOk());
                case ALTE_ADRESSE -> ergebnis.andExpect(status().isFound()).andExpect(redirectedUrl("/"));
                case ADMINISTRATOR, ADMINISTRATOR_SCHREIBEND, ADMINISTRATOR_MIT_UMLEITUNG, BEREICH ->
                        ergebnis.andExpect(status().isForbidden());
                case NUR_MIT_GATE -> ergebnis.andExpect(status().isNotFound());
                case LINK_OEFFENTLICH -> ergebnis.andExpect(status().isGone());
            }
        }
    }

    @Test
    void matrixAdministrator() throws Exception {
        for (Map.Entry<String, Zugriff> route : ROUTEN.entrySet()) {
            var ergebnis = mvc.perform(anfrage(route.getKey()).with(administrator()));
            switch (route.getValue()) {
                case OEFFENTLICH, ADMINISTRATOR -> ergebnis.andExpect(status().isOk());
                case ALTE_ADRESSE -> ergebnis.andExpect(status().isFound()).andExpect(redirectedUrl("/"));
                case LINK_OEFFENTLICH -> ergebnis.andExpect(status().isGone());
                case BEREICH -> ergebnis.andExpect(status().isFound());
                case ADMINISTRATOR_SCHREIBEND, ADMINISTRATOR_MIT_UMLEITUNG ->
                        assertThat(ergebnis.andReturn().getResponse().getStatus())
                                .as(route.getKey()).isBetween(200, 399);
                case NUR_MIT_GATE -> ergebnis.andExpect(status().isNotFound());
            }
        }
    }

    /** Ziel nach dem Login, wenn die Session auf der Bestaetigungs- oder Fehlerseite ablief. */
    @Test
    void formularadresseDesAnmeldeschlussesFuehrtZuDenEinstellungen() throws Exception {
        mvc.perform(get("/admin/einstellungen/anmeldeschluss").with(administrator()))
                .andExpect(status().isFound()).andExpect(redirectedUrl("/admin/einstellungen"));
    }

    @Test
    void andereRolleKommtNichtInDenAdminbereich() throws Exception {
        mvc.perform(get("/admin").with(user("gast@example.ch").roles(Rolle.HOCHZEIT.name())))
                .andExpect(status().isForbidden());
    }

    /** Die Startseite ist oeffentlich: Sie zeigt jeder Rolle nur ihren Bereich, dem ADMINISTRATOR alle. */
    @Test
    void startseiteZeigtNurEigeneBereiche() throws Exception {
        pruefeBereiche(mvc.perform(get("/")).andReturn().getResponse().getContentAsString(), Set.of());
        pruefeBereiche(mvc.perform(get("/").with(gastOhneRolle())).andReturn().getResponse().getContentAsString(),
                Set.of());
        for (Rolle rolle : Rolle.values()) {
            Set<Bereich> erlaubt = Arrays.stream(Bereich.values())
                    .filter(b -> rolle == Rolle.ADMINISTRATOR || rolle == b.rolle()).collect(Collectors.toSet());
            pruefeBereiche(mvc.perform(get("/").with(user("gast@example.ch").roles(rolle.name())))
                    .andReturn().getResponse().getContentAsString(), erlaubt);
        }
    }

    /** Orte, Foto und Kartenlink je Anlass (Story 4.3): nie ohne die Rolle im HTML. */
    private static final Map<Bereich, List<String>> NUR_MIT_ROLLE = Map.of(
            Bereich.APERO, List.of("Hünegg", "H%C3%BCnegg", "Hilterfingen", "Thunersee", "/img/anlass-apero"),
            Bereich.HOCHZEIT, List.of("Trinkhalle", "Matten", "Interlaken", "/img/anlass-hochzeit"),
            Bereich.FERIEN, List.of("Toskana", "Florenz", "Pisa", "/img/anlass-ferien"));

    private static void pruefeBereiche(String html, Set<Bereich> erlaubt) {
        NUR_MIT_ROLLE.forEach((bereich, angaben) -> angaben.forEach(angabe ->
                assertThat(html.contains(angabe)).as(angabe + " bei " + erlaubt)
                        .isEqualTo(erlaubt.contains(bereich))));
        for (Bereich bereich : Bereich.values()) {
            assertThat(html.contains("id=\"" + bereich.pfad() + "\"")).as(bereich + " bei " + erlaubt)
                    .isEqualTo(erlaubt.contains(bereich));
            assertThat(html.contains("href=\"#" + bereich.pfad() + "\"")).as(bereich + " bei " + erlaubt)
                    .isEqualTo(erlaubt.contains(bereich));
        }
        // Rueckmeldung (Story 5.2) ab einer Anlass-Rolle, darin nur die eigenen Anlaesse.
        boolean anlass = erlaubt.stream().anyMatch(b -> b != Bereich.WUNSCHLISTE);
        for (String angabe : new String[] {"id=\"rueckmeldung\"", "href=\"#rueckmeldung\"", "/gast/rueckmeldung"}) {
            assertThat(html.contains(angabe)).as(angabe + " bei " + erlaubt).isEqualTo(anlass);
        }
        for (Anlass a : Anlass.values()) {
            assertThat(html.contains("antworten[" + a.name() + "]")).as(a + " bei " + erlaubt)
                    .isEqualTo(erlaubt.contains(Bereich.valueOf(a.name())));
        }
        // Die Kurzvorstellung (Story 4.2) steht ab einer beliebigen Rolle da.
        for (String brautpaar : new String[] {"id=\"brautpaar\"", "href=\"#brautpaar\""}) {
            assertThat(html.contains(brautpaar)).as(brautpaar + " bei " + erlaubt).isEqualTo(!erlaubt.isEmpty());
        }
    }

    /** Jeder Bereich x jede Rolle, ohne Rolle, anonym; neue Werte in beiden Enums laufen von selbst mit. */
    @Test
    void jederBereichMitJederRolle() throws Exception {
        for (Bereich bereich : Bereich.values()) {
            String pfad = "/gast/" + bereich.pfad();
            mvc.perform(get(pfad)).andExpect(status().isFound()).andExpect(redirectedUrl("/login"));
            mvc.perform(get(pfad).with(gastOhneRolle())).andExpect(status().isForbidden());
            for (Rolle rolle : Rolle.values()) {
                boolean erlaubt = rolle == Rolle.ADMINISTRATOR || rolle == bereich.rolle();
                var antwort = mvc.perform(get(pfad).with(user("gast@example.ch").roles(rolle.name())))
                        .andReturn().getResponse();
                assertThat(antwort.getStatus()).as(pfad + " als " + rolle).isEqualTo(erlaubt ? 302 : 403);
                assertThat(antwort.getRedirectedUrl()).as(pfad + " als " + rolle)
                        .isEqualTo(erlaubt ? "/#" + bereich.pfad() : null);
            }
        }
    }

    /** Rueckmeldung (Story 5.2): lesen und senden mit jeder Anlass-Rolle, sonst 403. */
    @Test
    void rueckmeldungNurMitAnlassRolle() throws Exception {
        for (Rolle rolle : Rolle.values()) {
            for (String route : new String[] {"GET /gast/rueckmeldung", "POST /gast/rueckmeldung"}) {
                var antwort = mvc.perform(anfrage(route).with(user("gast@example.ch").roles(rolle.name())))
                        .andReturn().getResponse();
                boolean erlaubt = rolle != Rolle.WUNSCHLISTE;
                assertThat(antwort.getStatus()).as(route + " als " + rolle).isEqualTo(erlaubt ? 302 : 403);
                assertThat(antwort.getRedirectedUrl()).as(route + " als " + rolle)
                        .isEqualTo(erlaubt ? "/#rueckmeldung" : null);
            }
        }
    }

    @Test
    void gastUndApiNurEingeloggt() throws Exception {
        for (String pfad : new String[] {"/gast/irgendwas", "/api/irgendwas"}) {
            mvc.perform(get(pfad)).andExpect(status().isFound()).andExpect(redirectedUrl("/login"));
            mvc.perform(get(pfad).with(gastOhneRolle())).andExpect(status().isNotFound());
        }
    }

    @Test
    void unbekannterPfadBleibt404() throws Exception {
        mvc.perform(get("/gibtsnicht")).andExpect(status().isNotFound());
        mvc.perform(get("/logout")).andExpect(status().isNotFound());
    }

    @Test
    void ohneGateKeinVorschauFilter() throws Exception {
        // Gate aus (Vorgabe ausserhalb des Profils nas): Seiten ohne Vorschau-Cookie erreichbar.
        mvc.perform(get("/datenschutz")).andExpect(status().isOk());
        mvc.perform(get("/vorschau").param("ziel", "/admin")).andExpect(status().isNotFound());
    }

    @Test
    void administratorUmfasstAlleRollen() {
        Set<String> admin = authorities(rollenHierarchie.getReachableGrantedAuthorities(
                AuthorityUtils.createAuthorityList("ROLE_ADMINISTRATOR")));
        assertThat(admin).containsExactlyInAnyOrderElementsOf(
                Arrays.stream(Rolle.values()).map(r -> "ROLE_" + r.name()).toList());

        Set<String> hochzeit = authorities(rollenHierarchie.getReachableGrantedAuthorities(
                AuthorityUtils.createAuthorityList("ROLE_HOCHZEIT")));
        assertThat(hochzeit).containsExactly("ROLE_HOCHZEIT");
    }

    private Set<String> registrierteRouten() {
        Set<String> routen = new TreeSet<>();
        mappings.getHandlerMethods().forEach((info, methode) -> {
            if (!methode.getBeanType().getPackageName().startsWith(BASIS)) {
                return;
            }
            Set<RequestMethod> methoden = info.getMethodsCondition().getMethods();
            for (String muster : info.getPatternValues()) {
                if (methoden.isEmpty()) {
                    routen.add("* " + muster);
                }
                methoden.forEach(m -> routen.add(m.name() + " " + muster));
            }
        });
        return routen;
    }

    private static Set<String> authorities(Collection<? extends GrantedAuthority> liste) {
        Set<String> namen = new TreeSet<>();
        liste.forEach(a -> namen.add(a.getAuthority()));
        return namen;
    }

    /**
     * Pfad der Route; {@code {id...}} wird durch die ID des echten Haushalts ersetzt, bei
     * {@code POST .../loeschen} durch einen neuen Wegwerf-Gast.
     */
    private String pfad(String route) {
        long id = route.startsWith("POST ") && route.endsWith("/loeschen")
                ? neuerGast("wegwerf-" + (++wegwerfGaeste) + "@example.ch")
                : gastId;
        return route.substring(route.indexOf(' ') + 1).replaceAll("\\{id(:[^}]*)?}", String.valueOf(id))
                .replace("{token}", "unbekanntes-token")
                .replace("{bereich}", Bereich.values()[0].pfad());
    }

    /** Anfrage zur Route {@code METHODE pfad}; schreibende Methoden mit CSRF-Token. */
    private MockHttpServletRequestBuilder anfrage(String route) {
        HttpMethod methode = HttpMethod.valueOf(route.substring(0, route.indexOf(' ')));
        MockHttpServletRequestBuilder anfrage = request(methode, pfad(route));
        return HttpMethod.GET.equals(methode) ? anfrage : anfrage.with(csrf());
    }

    private static RequestPostProcessor gastOhneRolle() {
        return user("gast@example.ch").authorities(AuthorityUtils.NO_AUTHORITIES);
    }

    private static RequestPostProcessor administrator() {
        return user("admin@example.ch").roles(Rolle.ADMINISTRATOR.name());
    }
}
