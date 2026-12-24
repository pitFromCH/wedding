package ch.janaclaudio.hochzeit.rueckmeldung;

import ch.janaclaudio.hochzeit.testbasis.PostgresKontext;
import ch.janaclaudio.hochzeit.testbasis.Testdaten;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

/** {@link AnmeldeschlussIT} gegen PostgreSQL. */
@SpringBootTest(properties = {Testdaten.ADMIN_EMAIL_PROPERTY, Testdaten.ADMIN_PASSWORT_PROPERTY})
@Import(PostgresKontext.class)
class AnmeldeschlussPostgresIT extends AnmeldeschlussIT {
}
