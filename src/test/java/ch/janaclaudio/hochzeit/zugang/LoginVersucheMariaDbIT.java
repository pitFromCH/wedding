package ch.janaclaudio.hochzeit.zugang;

import ch.janaclaudio.hochzeit.testbasis.MariaDbKontext;
import ch.janaclaudio.hochzeit.testbasis.Testdaten;
import ch.janaclaudio.hochzeit.testbasis.UhrKontext;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

/** {@link LoginVersucheIT} gegen MariaDB. */
@SpringBootTest(properties = {Testdaten.ADMIN_EMAIL_PROPERTY, Testdaten.ADMIN_PASSWORT_PROPERTY})
@Import({MariaDbKontext.class, UhrKontext.class})
class LoginVersucheMariaDbIT extends LoginVersucheIT {

    @Override
    String wartendeSql() {
        // Ohne PROCESS-Recht nur eigene Verbindungen; laenger als 200 ms laeuft hier nur, wer wartet.
        return "SELECT COUNT(*) FROM information_schema.PROCESSLIST WHERE ID <> CONNECTION_ID()"
                + " AND COMMAND = 'Query' AND TIME_MS > 200";
    }
}
