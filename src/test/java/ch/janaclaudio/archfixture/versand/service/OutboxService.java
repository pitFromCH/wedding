// Absichtlich fehlerhafte Fixture fuer ArchitekturTest; nie als Vorlage verwenden.
package ch.janaclaudio.archfixture.versand.service;

import ch.janaclaudio.archfixture.zugang.service.KontoService;
import org.springframework.mail.javamail.JavaMailSender;

/** Verstoss: versand haengt von einem anderen Fachbereich ab (erlaubt waere nur zugang -> versand). */
public class OutboxService {
    KontoService konten;
    JavaMailSender smtp;
}
