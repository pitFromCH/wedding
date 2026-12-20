package ch.janaclaudio.hochzeit.gaeste.service;

import static ch.janaclaudio.hochzeit.testbasis.Importdateien.KOPF;
import static ch.janaclaudio.hochzeit.testbasis.Importdateien.csv;
import static ch.janaclaudio.hochzeit.testbasis.Importdateien.datei;
import static ch.janaclaudio.hochzeit.testbasis.Importdateien.xlsx;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ch.janaclaudio.hochzeit.common.Rolle;
import ch.janaclaudio.hochzeit.gaeste.service.ImportDateiLeser.Rohzeile;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Lesen von {@code .xlsx} und {@code .csv} (Story 2.3): Kopf, Kodierung, Trennzeichen, Grenzen. */
class ImportDateiLeserTest {

    private static List<Rohzeile> lies(String name, byte[] inhalt) {
        return ImportDateiLeser.lesen(name, new ByteArrayInputStream(inhalt));
    }

    /** Inhalt der Ankreuz-Spalten Apéro, Hochzeit, Ferien, Wunschliste. */
    private static Map<Rolle, String> kreuze(String apero, String hochzeit, String ferien, String wunschliste) {
        return Map.of(Rolle.APERO, apero, Rolle.HOCHZEIT, hochzeit, Rolle.FERIEN, ferien,
                Rolle.WUNSCHLISTE, wunschliste);
    }

    // ------------------------------------------------------------------- CSV

    @Test
    void csvAusExcelMitWindows1252UndSemikolon() {
        List<Rohzeile> zeilen = lies("gaeste.csv", datei("excel-windows-1252.csv"));

        assertThat(zeilen).containsExactly(
                new Rohzeile(2, "Müller", "Jürg", "juerg.mueller@example.ch", "DE", kreuze("x", "x", "", "")),
                new Rohzeile(3, "Géraud", "Zoë", "zoe.geraud@example.ch", "fr", kreuze("", "X", "", "")),
                new Rohzeile(4, "Schär", "Bärbel", "baerbel@example.ch", "", kreuze("", "", "", "x")));
    }

    @Test
    void csvMitBomKommaFreierReihenfolgeUndLeererZeile() {
        List<Rohzeile> zeilen = lies("liste.CSV", datei("utf8-bom-komma.csv"));

        assertThat(zeilen).containsExactly(
                new Rohzeile(2, "Muster", "Anna", "anna@example.ch", "it", kreuze("x", "ja", "", "")),
                new Rohzeile(4, "Beispiel", "Ben", "ben@example.ch", "EN", kreuze("", "", "1", "")));
    }

    @Test
    void csvUtf8OhneBomUndKopfEmail() {
        assertThat(lies("a.csv", datei("utf8-ohne-bom.csv")))
                .containsExactly(new Rohzeile(2, "Weiss", "Léa", "lea@example.ch", "FR", kreuze("x", "", "", "")));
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
        assertThat(ImportDateiLeser.Spalte.zu("Apéro")).contains(ImportDateiLeser.Spalte.APERO);
        assertThat(ImportDateiLeser.Spalte.zu(" APERO ")).contains(ImportDateiLeser.Spalte.APERO);
        assertThat(ImportDateiLeser.Spalte.zu("Wunsch liste")).contains(ImportDateiLeser.Spalte.WUNSCHLISTE);
        assertThat(ImportDateiLeser.Spalte.zu("Administrator")).isEmpty();
        assertThat(ImportDateiLeser.Spalte.zu("Rollen")).isEmpty();
        assertThat(ImportDateiLeser.Spalte.zu("Mail")).isEmpty();
        assertThat(ImportDateiLeser.Spalte.zu(null)).isEmpty();
    }

    @Test
    void fehlendeWerteAmZeilenendeSindLeer() {
        List<Rohzeile> zeilen = lies("a.csv", ("Name;Vorname;E-Mail;Sprache;Apéro;Hochzeit;Ferien;Wunschliste\nMuster;Anna\n")
                .getBytes(StandardCharsets.UTF_8));

        assertThat(zeilen).containsExactly(new Rohzeile(2, "Muster", "Anna", "", "", kreuze("", "", "", "")));
    }

    @Test
    void zellenMitZeilenumbruchVerschiebenDieZeilennummernNicht() {
        String text = "Name;Vorname;E-Mail;Sprache;Apéro;Hochzeit;Ferien;Wunschliste;Notiz\r\n"
                + "\"Muster\r\nMeier\";Anna;anna@x.ch;DE;x;;;;\"Zeile 1\nZeile 2\"\r\n"
                + "\r\n"
                + "Beispiel;Ben;ben@x.ch;EN;;;x;;\r\n"
                + "Klein;Kai;kai@x.ch;;;;x;;\n";

        List<Rohzeile> zeilen = lies("a.csv", text.getBytes(StandardCharsets.UTF_8));

        assertThat(zeilen).extracting(Rohzeile::zeile).containsExactly(2, 6, 7);
        assertThat(zeilen.getFirst().name()).isEqualTo("Muster\r\nMeier");
    }

    @Test
    void zeileNurMitFremdenSpaltenGiltAlsLeer() {
        List<Rohzeile> zeilen = lies("a.csv", ("Notiz;Name;Vorname;E-Mail;Sprache;Apéro;Hochzeit;Ferien;Wunschliste\n"
                + "nur Notiz;;;;;;;;\nx;M;A;a@b.ch;;;x;;\n").getBytes(StandardCharsets.UTF_8));

        assertThat(zeilen).extracting(Rohzeile::zeile).containsExactly(3);
    }

    // ------------------------------------------------------------------ XLSX

    @Test
    void xlsxErstesBlattMitZeilennummernWieInDerDatei() {
        byte[] mappe = xlsx(
                new String[] {"Sprache", "Wunschliste", "Hochzeit", "Notiz", "e-mail", "Vorname", "Name", "Ferien",
                        "Apero", "Administrator"},
                new String[] {"fr", null, "", "x", " anna@example.ch ", "Anna", "Muster", null, "X", "x"},
                null,
                new String[] {"", "ja", "1", null, "ben@example.ch", "Ben", "Beispiel", "", ""});

        assertThat(lies("Gäste.XLSX", mappe)).containsExactly(
                new Rohzeile(2, "Muster", "Anna", "anna@example.ch", "fr", kreuze("X", "", "", "")),
                new Rohzeile(4, "Beispiel", "Ben", "ben@example.ch", "", kreuze("", "1", "", "ja")));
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
        assertThatThrownBy(() -> lies("a.xlsx", xlsx(
                new String[] {"Name", "Vorname", "Mail", "Sprache", "Apéro", "Hochzeit", "Ferien", "Wunschliste"},
                new String[] {"M", "A", "a@b.ch", "DE", "x", "", "", ""}))).isInstanceOf(ImportUnlesbarException.class);
    }

    @Test
    void altesFormatOderFehlendeRollenspalteIstUnlesbar() {
        assertThatThrownBy(() -> lies("a.csv", datei("altes-format.csv")))
                .isInstanceOf(ImportUnlesbarException.class)
                .hasMessage("Pflichtspalte fehlt");
        assertThatThrownBy(() -> lies("a.xlsx", xlsx(
                new String[] {"Name", "Vorname", "E-Mail", "Sprache", "Apéro", "Hochzeit", "Wunschliste", "Rollen"},
                new String[] {"M", "A", "a@b.ch", "DE", "x", "", "", "Ferien"})))
                .isInstanceOf(ImportUnlesbarException.class);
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
        byte[] kopf = ("Name;Vorname;E-Mail;Sprache;Apéro;Hochzeit;Ferien;Wunschliste\nM;A;a@b.ch;DE;x;;;\n").getBytes(StandardCharsets.UTF_8);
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
            zeilen.add(new String[] {"Name" + i, "Vorname", "gast" + i + "@example.ch", "DE", "", "x", "", ""});
        }
        return zeilen.toArray(String[][]::new);
    }
}
