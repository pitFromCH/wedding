package ch.janaclaudio.hochzeit.zugang;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import ch.janaclaudio.hochzeit.common.Anmeldung;
import ch.janaclaudio.hochzeit.common.Sprache;
import ch.janaclaudio.hochzeit.testbasis.MariaDbKontext;
import ch.janaclaudio.hochzeit.testbasis.Testdaten;
import ch.janaclaudio.hochzeit.zugang.service.Einloesung;
import ch.janaclaudio.hochzeit.zugang.service.LinkEinloesung;
import java.util.Set;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * {@code POST /link/{token}}, wenn das Konto waehrend des Einloesens geaendert wurde
 * ({@link OptimisticLockingFailureException}, Story 3.2): nichts gespeichert, keine Anmeldung, der
 * Zustand wird neu gelesen.
 */
@SpringBootTest(properties = {Testdaten.ADMIN_EMAIL_PROPERTY, Testdaten.ADMIN_PASSWORT_PROPERTY})
@AutoConfigureMockMvc
@Import(MariaDbKontext.class)
class LinkControllerIT {

    private static final String PASSWORT = "Sonnenblume-42";

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private LinkEinloesung einloesung;

    @MockitoBean
    private Anmeldung anmeldung;

    @Test
    void gleichzeitigGesperrtGibt403() throws Exception {
        when(einloesung.einloesen(anyString(), anyString(), anyString()))
                .thenThrow(new OptimisticLockingFailureException("Konto geaendert"));
        when(einloesung.pruefe("tok")).thenReturn(new Einloesung(Einloesung.Stand.GESPERRT, Sprache.DE, Set.of(), null));

        mvc.perform(absenden())
                .andExpect(status().isForbidden())
                .andExpect(view().name("link/gesperrt"))
                .andExpect(content().string(Matchers.containsString(
                        "Euer Konto ist gesperrt. Bitte meldet euch bei uns.")));

        verify(anmeldung, never()).anmelden(any(), any(), any());
    }

    @Test
    void gleichzeitigGeaendertAberGueltigBittetUmErneuteEingabe() throws Exception {
        when(einloesung.einloesen(anyString(), anyString(), anyString()))
                .thenThrow(new OptimisticLockingFailureException("Konto geaendert"));
        when(einloesung.pruefe("tok")).thenReturn(new Einloesung(Einloesung.Stand.GUELTIG, Sprache.DE, Set.of(), null));

        mvc.perform(absenden())
                .andExpect(status().isOk())
                .andExpect(view().name("link/passwort-setzen"))
                .andExpect(content().string(Matchers.containsString(
                        "role=\"alert\">Das hat nicht geklappt. Bitte gebt euer Passwort nochmals ein.</p>")))
                .andExpect(content().string(Matchers.not(Matchers.containsString(PASSWORT))));

        verify(anmeldung, never()).anmelden(any(), any(), any());
    }

    private static MockHttpServletRequestBuilder absenden() {
        return post("/link/tok").with(csrf())
                .param("passwort", PASSWORT)
                .param("wiederholung", PASSWORT)
                .param("anzeigesprache", "de");
    }
}
