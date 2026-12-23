package ch.janaclaudio.hochzeit.versand;

import ch.janaclaudio.hochzeit.testbasis.PostgresKontext;
import ch.janaclaudio.hochzeit.testbasis.UhrKontext;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

/** {@link MassenversandIT} gegen PostgreSQL. */
@SpringBootTest(properties = {
        "app.versand.intervall=PT1H",
        "app.versand.etappe=3",
        "app.versand.pause=PT1M",
        "app.versand.warten=PT2S",
        "app.versand.tageskontingent=8"})
@Import({PostgresKontext.class, UhrKontext.class})
class MassenversandPostgresIT extends MassenversandIT {
}
