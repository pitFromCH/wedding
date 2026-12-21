package ch.janaclaudio.hochzeit.versand;

import ch.janaclaudio.hochzeit.testbasis.MailpitKontext;
import ch.janaclaudio.hochzeit.testbasis.MariaDbKontext;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

/** {@link VersandIT} gegen MariaDB und Mailpit. */
@SpringBootTest(properties = {
        "zugang.admin.email=admin@example.ch",
        "zugang.admin.passwort=Admin-Passwort-1",
        "app.basis-url=https://hochzeit.example/",
        "app.mail.absender=hochzeit@example.ch",
        "app.versand.intervall=PT1H",
        "app.versand.warten=PT2S"})
@Import({MariaDbKontext.class, MailpitKontext.class})
class VersandMariaDbIT extends VersandIT {
}
