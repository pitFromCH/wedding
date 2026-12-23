package ch.janaclaudio.hochzeit.zugang;

import ch.janaclaudio.hochzeit.testbasis.MailpitKontext;
import ch.janaclaudio.hochzeit.testbasis.MariaDbKontext;
import ch.janaclaudio.hochzeit.testbasis.Testdaten;
import ch.janaclaudio.hochzeit.testbasis.UhrKontext;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

/** {@link PasswortVergessenIT} gegen MariaDB und Mailpit. */
@SpringBootTest(properties = {
        Testdaten.ADMIN_EMAIL_PROPERTY,
        Testdaten.ADMIN_PASSWORT_PROPERTY,
        "app.versand.intervall=PT1H",
        PasswortVergessenIT.FENSTER_PROPERTY})
@Import({MariaDbKontext.class, MailpitKontext.class, UhrKontext.class})
class PasswortVergessenMariaDbIT extends PasswortVergessenIT {
}
