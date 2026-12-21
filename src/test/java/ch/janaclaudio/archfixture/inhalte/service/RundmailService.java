// Absichtlich fehlerhafte Fixture fuer ArchitekturTest; nie als Vorlage verwenden.
package ch.janaclaudio.archfixture.inhalte.service;

import jakarta.mail.internet.MimeMessage;
import org.springframework.mail.javamail.JavaMailSender;

/** Verstoss: Spring Mail und JavaMail ausserhalb von versand. */
public class RundmailService {
    JavaMailSender smtp;
    MimeMessage nachricht;
}
