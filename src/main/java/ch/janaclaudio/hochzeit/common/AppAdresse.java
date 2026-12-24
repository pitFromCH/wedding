package ch.janaclaudio.hochzeit.common;

import org.springframework.util.StringUtils;

/**
 * Absolute Adresse der App aus {@code app.basis-url} und Kontextpfad, nie aus dem Request (Links in Mails,
 * Link-Vorschau).
 */
public final class AppAdresse {

    private AppAdresse() {
    }

    /** {@code {basis-url}{kontextpfad}/}, die Homepage, ohne doppelte Schraegstriche. */
    public static String startseite(String basisUrl, String kontextpfad) {
        if (!StringUtils.hasText(basisUrl)) {
            throw new IllegalStateException("app.basis-url (APP_BASIS_URL) fehlt");
        }
        String basis = basisUrl.strip().replaceAll("/+$", "");
        String pfad = kontextpfad == null ? "" : kontextpfad.strip().replaceAll("/+$", "");
        if (!pfad.isEmpty() && !pfad.startsWith("/")) {
            pfad = "/" + pfad;
        }
        return basis + pfad + "/";
    }
}
