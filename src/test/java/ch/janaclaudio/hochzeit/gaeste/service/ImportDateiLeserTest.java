package ch.janaclaudio.hochzeit.gaeste.service;

import static ch.janaclaudio.hochzeit.testbasis.Importdateien.KOPF;
import static ch.janaclaudio.hochzeit.testbasis.Importdateien.csv;
import static ch.janaclaudio.hochzeit.testbasis.Importdateien.datei;
import static ch.janaclaudio.hochzeit.testbasis.Importdateien.xlsx;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ch.janaclaudio.hochzeit.gaeste.service.ImportDateiLeser.Rohzeile;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Lesen von {@code .xlsx} und {@code .csv} (Story 2.3): Kopf, Kodierung, Trennzeichen, Grenzen. */
class ImportDateiLeserTest {

    private static List<Rohzeile> lies(String name, byte[] inhalt) {
        return ImportDateiLeser.lesen(name, new ByteArrayInputStream(inhalt));
    }

    // ------------------------------------------------------------------- CSV

    @Test
    void csvAusExcelMitWindows1252UndSemikolon() {
        List<Rohzeile> zeilen = lies("gaeste.csv", datei("excel-windows-1252.csv"));

        assertThat(zeilen).containsExactly(
                new Rohzeile(2, "Müller", "Jürg", "juerg.mueller@example.ch", "Apéro, Hochzeit", "DE"),
                new Rohzeile(3, "Géraud", "Zoë", "zoe.geraud@example.ch", "Hochzeit", "fr"),
                new Rohzeile(4, "Schär", "Bärbel", "baerbel@example.ch", "Wunschliste", ""));
    }

    @Test
    void csvMitBomKommaFreierReihenfolgeUndLeererZeile() {
        List<Rohzeile> zeilen = lies("liste.CSV", datei("utf8-bom-komma.csv"));

        assertThat(zeilen).containsExactly(
                new Rohzeile(2, "Muster", "Anna", "anna@example.ch", "apero,hochzeit", "it"),
                new Rohzeile(4, "Beispiel", "Ben", "ben@example.ch", "Ferien", "EN"));
    }

    @Test
    void csvUtf8OhneBomUndKopfEmail() {
        assertThat(lies("a.csv", datei("utf8-ohne-bom.csv")))
                .containsExactly(new Rohzeile(2, "Weiss", "Léa", "lea@example.ch", "Apéro", "FR"));
    }

    @Test
    void kodierung() {
        byte[] utf8 = "Zoë".getBytes(StandardCharsets.UTF_8);
        byte[] bom = {(byte) 0xEF, (byte) 0xBB, (byte) 0xBF, 'a'};
        byte[] cp1252 = {'Z', 'o', (byte) 0xEB, ' ', (byte) 0x80};

        assertThat(ImportDateiLeser.dekodieren(utf8)).isEqualTo("Zoë");
        assertThat(ImportDateiLeser.dekodieren(bom)).isEqualTo("a");
        assertThat(ImportDateiLeser.dekodieren(cp1252)).isEqualTo("Zoë €");
    }

    @Test
    void trennzeichenAusDerKopfzeile() {
        assertThat(ImportDateiLeser.trennzeichen("\nName;Vorname\nx,y")).isEqualTo(';');
        assertThat(ImportDateiLeser.trennzeichen("Name,Vorname\nx;y")).isEqualTo(',');
    }

    @Test
    void kopfVarianten() {
        assertThat(ImportDateiLeser.Spalte.zu(" E - Mail ")).contains(ImportDateiLeser.Spalte.EMAIL);
        assertThat(ImportDateiLeser.Spalte.zu("EMAIL")).contains(ImportDateiLeser.Spalte.EMAIL);
        assertThat(ImportDateiLeser.Spalte.zu("\uFEFFName")).contains(ImportDateiLeser.Spalte.NAME);
        assertThat(ImportDateiLeser.Spalte.zu("Vor\u00A0name")).contains(ImportDateiLeser.Spalte.VORNAME);
        assertThat(ImportDateiLeser.Spalte.zu("Mail")).isEmpty();
        assertThat(ImportDateiLeser.Spalte.zu(null)).isEmpty();
    }

    @Test
    void fehlendeWerteAmZeilenendeSindLeer() {
        List<Rohzeile> zeilen = lies("a.csv", "Name;Vorname;E-Mail;Rollen;Sprache\nMuster;Anna\n"
                .getBytes(StandardCharsets.UTF_8));

        assertThat(zeilen).containsExactly(new Rohzeile(2, "Muster", "Anna", "", "", ""));
    }

    @Test
    void zellenMitZeilenumbruchVerschiebenDieZeilennummernNicht() {
        String text = "Name;Vorname;E-Mail;Rollen;Sprache\r\n"
                + "\"Muster\r\nMeier\";Anna;anna@x.ch;\"Apéro,\nHochzeit\";DE\r\n"
                + "\r\n"
                + "Beispiel;Ben;ben@x.ch;Ferien;EN\r\n"
                + "Klein;Kai;kai@x.ch;Ferien;\n";

        List<Rohzeile> zeilen = lies("a.csv", text.getBytes(StandardCharsets.UTF_8));

        assertThat(zeilen).extracting(Rohzeile::zeile).containsExactly(2, 6, 7);
        assertThat(zeilen.getFirst().name()).isEqualTo("Muster\r\nMeier");
    }

    @Test
    void zeileNurMitFremdenSpaltenGiltAlsLeer() {
        List<Rohzeile> zeilen = lies("a.csv", "Notiz;Name;Vorname;E-Mail;Rollen;Sprache\nnur Notiz;;;;;\nx;M;A;a@b.ch;H;\n"
                .getBytes(StandardCharsets.UTF_8));

        assertThat(zeilen).extracting(Rohzeile::zeile).containsExactly(3);
    }

    // ------------------------------------------------------------------ XLSX

    @Test
    void xlsxErstesBlattMitZeilennummernWieInDerDatei() {
        byte[] mappe = xlsx(
                new String[] {"Sprache", "Rollen", "Notiz", "e-mail", "Vorname", "Name"},
                new String[] {"fr", "Apéro", "x", " anna@example.ch ", "Anna", "Muster"},
                null,
                new String[] {"", "Hochzeit", null, "ben@example.ch", "Ben", "Beispiel"});

        assertThat(lies("Gäste.XLSX", mappe)).containsExactly(
                new Rohzeile(2, "Muster", "Anna", "anna@example.ch", "Apéro", "fr"),
                new Rohzeile(4, "Beispiel", "Ben", "ben@example.ch", "Hochzeit", ""));
    }

    // ------------------------------------------------------------- Unlesbar

    @Test
    void falscheEndungIstUnlesbar() {
        for (String name : new String[] {"gaeste.pdf", "gaeste.xls", "gaeste", null}) {
            assertThatThrownBy(() -> lies(name, csv(KOPF))).as(String.valueOf(name))
                    .isInstanceOf(ImportUnlesbarException.class);
        }
    }

    @Test
    void kaputteXlsxIstUnlesbar() {
        assertThatThrownBy(() -> lies("kaputt.xlsx", datei("kaputt.xlsx")))
                .isInstanceOf(ImportUnlesbarException.class)
                .hasMessage("Datei kaputt");
        assertThatThrownBy(() -> lies("csv-als.xlsx", datei("utf8-ohne-bom.csv")))
                .isInstanceOf(ImportUnlesbarException.class);
    }

    @Test
    void leereDateiOderNurKopfIstUnlesbar() {
        assertThatThrownBy(() -> lies("leer.csv", datei("leer.csv"))).isInstanceOf(ImportUnlesbarException.class);
        assertThatThrownBy(() -> lies("nur-kopf.csv", datei("nur-kopf.csv")))
                .isInstanceOf(ImportUnlesbarException.class);
        assertThatThrownBy(() -> lies("leer.csv", "\n \n".getBytes(StandardCharsets.UTF_8)))
                .isInstanceOf(ImportUnlesbarException.class);
        assertThatThrownBy(() -> lies("leer.xlsx", xlsx())).isInstanceOf(ImportUnlesbarException.class);
    }

    @Test
    void fehlendePflichtspalteIstUnlesbar() {
        assertThatThrownBy(() -> lies("a.csv", datei("ohne-sprache.csv")))
                .isInstanceOf(ImportUnlesbarException.class)
                .hasMessage("Pflichtspalte fehlt");
        assertThatThrownBy(() -> lies("a.xlsx", xlsx(new String[] {"Name", "Vorname", "Mail", "Rollen", "Sprache"},
                new String[] {"M", "A", "a@b.ch", "Apéro", "DE"}))).isInstanceOf(ImportUnlesbarException.class);
    }

    @Test
    void nichtLesbarerStromIstUnlesbar() {
        InputStream defekt = new InputStream() {
            @Override
            public int read() throws IOException {
                throw new IOException("defekt");
            }
        };

        assertThatThrownBy(() -> ImportDateiLeser.lesen("a.csv", defekt)).isInstanceOf(ImportUnlesbarException.class);
    }

    // --------------------------------------------------------------- Grenzen

    @Test
    void hoechstens500Datenzeilen() {
        assertThat(lies("a.csv", csv(zeilen(500)))).hasSize(500);
        assertThatThrownBy(() -> lies("a.csv", csv(zeilen(501)))).isInstanceOf(ImportZuGrossException.class);
        assertThatThrownBy(() -> lies("a.xlsx", xlsx(zeilen(501)))).isInstanceOf(ImportZuGrossException.class);
    }

    @Test
    void hoechstensEinMegabyte() {
        byte[] genau = new byte[ImportDateiLeser.MAX_BYTES];
        Arrays.fill(genau, (byte) '\n');
        byte[] kopf = "Name;Vorname;E-Mail;Rollen;Sprache\nM;A;a@b.ch;Apéro;DE\n".getBytes(StandardCharsets.UTF_8);
        System.arraycopy(kopf, 0, genau, 0, kopf.length);

        assertThat(lies("a.csv", genau)).hasSize(1);
        assertThatThrownBy(() -> lies("a.csv", Arrays.copyOf(genau, genau.length + 1)))
                .isInstanceOf(ImportZuGrossException.class);
    }

    /** Kopf und {@code anzahl} gueltige Datenzeilen. */
    private static String[][] zeilen(int anzahl) {
        List<String[]> zeilen = new ArrayList<>();
        zeilen.add(KOPF);
        for (int i = 1; i <= anzahl; i++) {
            zeilen.add(new String[] {"Name" + i, "Vorname", "gast" + i + "@example.ch", "Hochzeit", "DE"});
        }
        return zeilen.toArray(String[][]::new);
    }
}
