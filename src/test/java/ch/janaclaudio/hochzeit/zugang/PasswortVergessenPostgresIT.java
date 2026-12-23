package ch.janaclaudio.hochzeit.zugang;

import ch.janaclaudio.hochzeit.testbasis.MailpitKontext;
import ch.janaclaudio.hochzeit.testbasis.PostgresKontext;
import ch.janaclaudio.hochzeit.testbasis.Testdaten;
import ch.janaclaudio.hochzeit.testbasis.UhrKontext;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

/** {@link PasswortVergessenIT} gegen PostgreSQL und Mailpit. */
@SpringBootTest(properties = {
        Testdaten.ADMIN_EMAIL_PROPERTY,
        Testdaten.ADMIN_PASSWORT_PROPERTY,
        "app.versand.intervall=PT1H",
        PasswortVergessenIT.FENSTER_PROPERTY})
@Import({PostgresKontext.class, MailpitKontext.class, UhrKontext.class})
class PasswortVergessenPostgresIT extends PasswortVergessenIT {
}
