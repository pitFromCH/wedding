package ch.janaclaudio.hochzeit.zugang;

import ch.janaclaudio.hochzeit.testbasis.PostgresKontext;
import ch.janaclaudio.hochzeit.testbasis.Testdaten;
import ch.janaclaudio.hochzeit.testbasis.UhrKontext;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

/** {@link LoginVersucheIT} gegen PostgreSQL. */
@SpringBootTest(properties = {Testdaten.ADMIN_EMAIL_PROPERTY, Testdaten.ADMIN_PASSWORT_PROPERTY})
@Import({PostgresKontext.class, UhrKontext.class})
class LoginVersuchePostgresIT extends LoginVersucheIT {

    @Override
    String wartendeSql() {
        return "SELECT COUNT(*) FROM pg_stat_activity WHERE wait_event_type = 'Lock'";
    }
}
