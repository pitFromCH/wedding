package ch.janaclaudio.hochzeit.common;

import java.util.Locale;
import java.util.Optional;

/**
 * Unterstuetzte Oberflaechensprachen. {@link #code()} ist der Wert fuer Parameter und Cookie,
 * {@link #htmlTag()} der Wert fuer {@code <html lang>}.
 */
public enum Sprache {
    DE("de", "de-CH"),
    FR("fr", "fr-CH"),
    IT("it", "it-CH"),
    EN("en", "en");

    /** Sprache bei unbekannter Browsersprache und fuer ungueltige Werte. */
    public static final Sprache STANDARD = DE;

    private final String code;
    private final String htmlTag;

    Sprache(String code, String htmlTag) {
        this.code = code;
        this.htmlTag = htmlTag;
    }

    public String code() {
        return code;
    }

    public String htmlTag() {
        return htmlTag;
    }

    /**
     * @return Locale nur mit Sprachteil, passend zu {@code messages_<code>.properties}
     */
    public Locale locale() {
        return Locale.of(code);
    }

    /**
     * @return die Sprache zum Sprachteil der Locale (Region wird ignoriert), sonst leer
     */
    public static Optional<Sprache> von(Locale locale) {
        if (locale == null) {
            return Optional.empty();
        }
        for (Sprache sprache : values()) {
            if (sprache.code.equals(locale.getLanguage())) {
                return Optional.of(sprache);
            }
        }
        return Optional.empty();
    }
}
