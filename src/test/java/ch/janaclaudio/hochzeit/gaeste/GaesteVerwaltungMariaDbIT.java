package ch.janaclaudio.hochzeit.gaeste;

import ch.janaclaudio.hochzeit.testbasis.MariaDbKontext;
import ch.janaclaudio.hochzeit.testbasis.Testdaten;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

/** {@link GaesteVerwaltungIT} gegen MariaDB. */
@SpringBootTest(properties = {Testdaten.ADMIN_EMAIL_PROPERTY, Testdaten.ADMIN_PASSWORT_PROPERTY})
@Import(MariaDbKontext.class)
class GaesteVerwaltungMariaDbIT extends GaesteVerwaltungIT {
}
