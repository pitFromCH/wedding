package ch.janaclaudio.hochzeit.common;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.servlet.http.Part;
import java.util.Collection;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.servlet.FlashMap;
import org.springframework.web.servlet.support.SessionFlashMapManager;

/** Zu grosse Uploads fuehren eingeloggte Benutzer zurueck auf die Seite (Story 2.3). */
class UploadGrenzeFilterTest {

    private final UploadGrenzeFilter filter = new UploadGrenzeFilter();

    @AfterEach
    void abmelden() {
        SecurityContextHolder.clearContext();
    }

    /** Multipart-POST, dessen Parsing mit {@code fehler} scheitert ({@code null}: gelingt). */
    private static MockHttpServletRequest upload(String fehler) {
        MockHttpServletRequest anfrage = new MockHttpServletRequest("POST", "/produktion/admin/gaeste/import") {
            @Override
            public Collection<Part> getParts() {
                if (fehler != null) {
                    throw new IllegalStateException(fehler);
                }
                return List.of();
            }
        };
        anfrage.setContextPath("/produktion");
        anfrage.setContentType("multipart/form-data; boundary=x");
        return anfrage;
    }

    private static void anmelden() {
        SecurityContextHolder.getContext().setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                "admin@example.ch", null, AuthorityUtils.createAuthorityList("ROLE_ADMINISTRATOR")));
    }

    @Test
    void zuGrosserUploadFuehrtMitFlashZurueck() throws Exception {
        anmelden();
        MockHttpServletRequest anfrage = upload("The field datei exceeds its maximum permitted size of 1048576 bytes.");
        MockHttpServletResponse antwort = new MockHttpServletResponse();
        MockFilterChain kette = new MockFilterChain();

        filter.doFilter(anfrage, antwort, kette);

        assertThat(kette.getRequest()).as("Kette nicht weiter").isNull();
        assertThat(antwort.getStatus()).isEqualTo(302);
        assertThat(antwort.getRedirectedUrl()).isEqualTo("/produktion/admin/gaeste/import");
        @SuppressWarnings("unchecked")
        List<FlashMap> flash = (List<FlashMap>) anfrage.getSession()
                .getAttribute(SessionFlashMapManager.class.getName() + ".FLASH_MAPS");
        assertThat(flash).singleElement().satisfies(f -> {
            assertThat(f.get(UploadGrenzeFilter.FLASH_ZU_GROSS)).isEqualTo(Boolean.TRUE);
            assertThat(f.getTargetRequestPath()).isEqualTo("/produktion/admin/gaeste/import");
        });
    }

    @Test
    void ohneLoginOderBeiAnderenFehlernLaeuftDieKetteWeiter() throws Exception {
        MockFilterChain anonym = new MockFilterChain();
        filter.doFilter(upload("exceeds its maximum permitted size"), new MockHttpServletResponse(), anonym);
        assertThat(anonym.getRequest()).isNotNull();

        anmelden();
        MockFilterChain kaputt = new MockFilterChain();
        filter.doFilter(upload("Stream ended unexpectedly"), new MockHttpServletResponse(), kaputt);
        assertThat(kaputt.getRequest()).isNotNull();

        MockFilterChain gut = new MockFilterChain();
        filter.doFilter(upload(null), new MockHttpServletResponse(), gut);
        assertThat(gut.getRequest()).isNotNull();
    }

    @Test
    void nurMultipartPost() {
        MockHttpServletRequest get = upload(null);
        get.setMethod("GET");
        MockHttpServletRequest formular = new MockHttpServletRequest("POST", "/admin/gaeste/neu");
        formular.setContentType("application/x-www-form-urlencoded");

        assertThat(filter.shouldNotFilter(get)).isTrue();
        assertThat(filter.shouldNotFilter(formular)).isTrue();
        assertThat(filter.shouldNotFilter(upload(null))).isFalse();
    }
}
