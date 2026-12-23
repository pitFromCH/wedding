package ch.janaclaudio.hochzeit.versand.service;

import ch.janaclaudio.hochzeit.common.Sprache;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.springframework.context.MessageSource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import org.thymeleaf.context.Context;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.templatemode.TemplateMode;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;

/**
 * Rendert Mails aus {@code templates/mail/} (HTML und Text-Alternative) in der Sprache des
 * Empfaengers; alle Texte aus den Message-Bundles. Eigene Template-Engine, damit die Text-Vorlagen
 * die Web-Konfiguration nicht beruehren.
 */
@Component
class MailVorlagen {

    /** Content-ID des eingebetteten Kopfbilds ({@code cid:kopfbild} in den HTML-Vorlagen). */
    static final String KOPFBILD_CID = "kopfbild";

    /** Kopfbild: das Foto der Gaeste-Startseite, verkleinert auf 1200 px Breite (rund 95 KB). */
    static final ClassPathResource KOPFBILD = new ClassPathResource("mail/kopfbild.jpg");

    /** Gueltigkeit eines Links in Tagen (Text in der Mail). */
    static final int LINK_TAGE = 14;

    private final SpringTemplateEngine engine = new SpringTemplateEngine();
    private final MessageSource texte;

    MailVorlagen(MessageSource texte) {
        this.texte = texte;
        engine.addTemplateResolver(resolver("*.html", TemplateMode.HTML, 1));
        engine.addTemplateResolver(resolver("*.txt", TemplateMode.TEXT, 2));
        engine.setTemplateEngineMessageSource(texte);
    }

    /** Fertige Mail ohne Empfaenger. */
    record Mail(String betreff, String html, String text) {
    }

    /** Mail mit persoenlichem Link; Betreff, Text und Hinweis je nach {@link LinkText}. */
    Mail magicLink(LinkText art, String vorname, String link, Sprache sprache) {
        Locale locale = sprache.locale();
        Context modell = new Context(locale, Map.of(
                "betreff", betreff(art, locale),
                "vorname", vorname,
                "text", text(art, locale),
                "link", link,
                "hinweis", hinweis(art, locale),
                "lang", sprache.htmlTag()));
        return new Mail(
                betreff(art, locale),
                engine.process("magic-link.html", modell),
                engine.process("magic-link.txt", modell));
    }

    /** Dieselben Texte wie {@link #magicLink} fuer die Vorschau im Admin, ohne Link. */
    MailVorschau magicLinkVorschau(LinkText art, String vorname, Sprache sprache, String absender) {
        Locale locale = sprache.locale();
        return new MailVorschau(sprache,
                absenderName(sprache) + " <" + absender + ">",
                betreff(art, locale),
                texte.getMessage("mail.link.anrede", new Object[] {vorname}, locale),
                text(art, locale),
                texte.getMessage("mail.link.knopf", null, locale),
                hinweis(art, locale),
                texte.getMessage("mail.link.gruss", null, locale));
    }

    private String betreff(LinkText art, Locale locale) {
        return texte.getMessage(art.schluessel() + ".betreff", null, locale);
    }

    private String text(LinkText art, Locale locale) {
        return texte.getMessage(art.schluessel() + ".text", null, locale);
    }

    private String hinweis(LinkText art, Locale locale) {
        return texte.getMessage(art.schluessel() + ".hinweis", new Object[] {LINK_TAGE}, locale);
    }

    /** Mail „Passwort vergessen“ mit persoenlichem Link, ohne Namen. */
    Mail passwortVergessen(String link, Sprache sprache) {
        Locale locale = sprache.locale();
        Context modell = new Context(locale, Map.of(
                "link", link,
                "tage", LINK_TAGE,
                "lang", sprache.htmlTag()));
        return new Mail(
                texte.getMessage("mail.passwort.betreff", null, locale),
                engine.process("passwort-vergessen.html", modell),
                engine.process("passwort-vergessen.txt", modell));
    }

    /** Anzeigename des Absenders in der Sprache. */
    String absenderName(Sprache sprache) {
        return texte.getMessage("marke.namen", null, sprache.locale());
    }

    private static ClassLoaderTemplateResolver resolver(String muster, TemplateMode modus, int reihenfolge) {
        ClassLoaderTemplateResolver resolver = new ClassLoaderTemplateResolver();
        resolver.setPrefix("templates/mail/");
        resolver.setResolvablePatterns(Set.of(muster));
        resolver.setTemplateMode(modus);
        resolver.setCharacterEncoding("UTF-8");
        resolver.setCheckExistence(true);
        resolver.setOrder(reihenfolge);
        return resolver;
    }
}
