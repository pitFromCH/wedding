package ch.janaclaudio.hochzeit.gaeste.service;

import ch.janaclaudio.hochzeit.common.Rolle;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.StringReader;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.dhatim.fastexcel.reader.Cell;
import org.dhatim.fastexcel.reader.ReadableWorkbook;
import org.dhatim.fastexcel.reader.Row;

/**
 * Liest eine Gaesteliste ({@code .xlsx} oder {@code .csv}) in Rohzeilen, ohne sie fachlich zu
 * pruefen. Die Datei wird nur im Speicher gelesen (hoechstens {@value #MAX_BYTES} Bytes), nie
 * auf die Platte geschrieben.
 *
 * <p><b>Bibliotheken (AR-35):</b> {@code org.dhatim:fastexcel-reader} liest {@code .xlsx} als
 * Stream (wenig Speicher, rund 100 KB plus aalto-xml und commons-compress) statt Apache POI
 * (mehrere MB, viele Abhaengigkeiten); {@code org.apache.commons:commons-csv} ist der verbreitete,
 * kleine CSV-Leser ohne weitere Abhaengigkeiten. Beide stehen unter der Apache-2.0-Lizenz.
 *
 * <p><b>Regeln:</b> Pflichtspalten sind Name, Vorname, E-Mail, Sprache und die vier Ankreuz-Spalten
 * Apéro, Hochzeit, Ferien, Wunschliste. Sie werden ueber die Kopfzeile erkannt (Gross-/Kleinschreibung,
 * Leerraum und Akzente zaehlen nicht, Reihenfolge frei, weitere Spalten wie „Administrator“ werden
 * ignoriert, „Email“ gilt als „E-Mail“). CSV: Trennzeichen {@code ;} oder {@code ,} aus der Kopfzeile, Kodierung UTF-8 (mit
 * oder ohne BOM), sonst Windows-1252. XLSX: erstes Blatt. Leere Zeilen werden uebersprungen;
 * Zeilennummern zaehlen wie in der Datei (Kopfzeile = 1).
 */
public final class ImportDateiLeser {

    /** Hoechstens 1 MB. */
    public static final int MAX_BYTES = 1024 * 1024;

    /** Hoechstens so viele (nicht leere) Datenzeilen. */
    public static final int MAX_ZEILEN = 500;

    private static final byte[] UTF8_BOM = {(byte) 0xEF, (byte) 0xBB, (byte) 0xBF};
    private static final Charset WINDOWS_1252 = Charset.forName("windows-1252");

    /** Pflichtspalten mit den erkannten (normalisierten) Kopf-Bezeichnungen. */
    enum Spalte {
        NAME(null, "name"),
        VORNAME(null, "vorname"),
        EMAIL(null, "e-mail", "email"),
        SPRACHE(null, "sprache"),
        APERO(Rolle.APERO, "apero"),
        HOCHZEIT(Rolle.HOCHZEIT, "hochzeit"),
        FERIEN(Rolle.FERIEN, "ferien"),
        WUNSCHLISTE(Rolle.WUNSCHLISTE, "wunschliste");

        /** Rolle einer Ankreuz-Spalte, sonst {@code null}. */
        private final Rolle rolle;
        private final List<String> bezeichnungen;

        Spalte(Rolle rolle, String... bezeichnungen) {
            this.rolle = rolle;
            this.bezeichnungen = List.of(bezeichnungen);
        }

        static Optional<Spalte> zu(String kopf) {
            String normalisiert = normalisiereKopf(kopf);
            return Arrays.stream(values()).filter(s -> s.bezeichnungen.contains(normalisiert)).findFirst();
        }
    }

    /**
     * Eine nicht leere Datenzeile mit den Werten der Pflichtspalten (getrimmt, nie {@code null}).
     *
     * @param zeile Zeilennummer wie in der Datei (Kopfzeile = 1)
     * @param kreuze Inhalt der Ankreuz-Spalte je Rolle (APERO, HOCHZEIT, FERIEN, WUNSCHLISTE)
     */
    record Rohzeile(int zeile, String name, String vorname, String email, String sprache,
            Map<Rolle, String> kreuze) {

        Rohzeile {
            kreuze = Map.copyOf(kreuze);
        }

        @Override
        public String toString() {
            return "Rohzeile[zeile=" + zeile + "]";
        }
    }

    private ImportDateiLeser() {
    }

    /**
     * @param dateiname Name der Datei; die Endung ({@code .xlsx} oder {@code .csv}) bestimmt das Format
     * @throws ImportUnlesbarException bei falscher Endung, leerer oder kaputter Datei, fehlender Pflichtspalte
     *         oder ohne Datenzeile
     * @throws ImportZuGrossException ueber {@value #MAX_BYTES} Bytes oder {@value #MAX_ZEILEN} Datenzeilen
     */
    static List<Rohzeile> lesen(String dateiname, InputStream inhalt) {
        Format format = Format.aus(dateiname);
        byte[] bytes = einlesen(inhalt);
        if (bytes.length == 0) {
            throw new ImportUnlesbarException("Datei leer");
        }
        List<Rohzeile> zeilen;
        try {
            zeilen = switch (format) {
                case XLSX -> xlsx(bytes);
                case CSV -> csv(bytes);
            };
        } catch (ImportUnlesbarException | ImportZuGrossException e) {
            throw e;
        } catch (IOException | RuntimeException e) {
            throw new ImportUnlesbarException("Datei kaputt", e);
        }
        if (zeilen.isEmpty()) {
            throw new ImportUnlesbarException("Keine Datenzeile");
        }
        return zeilen;
    }

    private enum Format {
        XLSX, CSV;

        static Format aus(String dateiname) {
            String name = dateiname == null ? "" : dateiname.strip().toLowerCase(Locale.ROOT);
            if (name.endsWith(".xlsx")) {
                return XLSX;
            }
            if (name.endsWith(".csv")) {
                return CSV;
            }
            throw new ImportUnlesbarException("Falsche Endung");
        }
    }

    private static byte[] einlesen(InputStream inhalt) {
        try (inhalt) {
            byte[] bytes = inhalt.readNBytes(MAX_BYTES + 1);
            if (bytes.length > MAX_BYTES) {
                throw new ImportZuGrossException("Datei groesser als " + MAX_BYTES + " Bytes");
            }
            return bytes;
        } catch (IOException e) {
            throw new ImportUnlesbarException("Datei nicht lesbar", e);
        }
    }

    // ------------------------------------------------------------------ XLSX

    private static List<Rohzeile> xlsx(byte[] bytes) throws IOException {
        try (ReadableWorkbook mappe = new ReadableWorkbook(new ByteArrayInputStream(bytes));
                Stream<Row> zeilen = mappe.getFirstSheet().openStream()) {
            Iterator<Tabellenzeile> tabelle = zeilen
                    .map(z -> new Tabellenzeile(z.getRowNum(), zellen(z)))
                    .iterator();
            return auswerten(tabelle);
        }
    }

    private static List<String> zellen(Row zeile) {
        List<String> werte = new ArrayList<>(zeile.getCellCount());
        for (int i = 0; i < zeile.getCellCount(); i++) {
            werte.add(zeile.getOptionalCell(i).map(Cell::getText).orElse(""));
        }
        return werte;
    }

    // ------------------------------------------------------------------- CSV

    private static List<Rohzeile> csv(byte[] bytes) throws IOException {
        String text = dekodieren(bytes);
        char trennzeichen = trennzeichen(text);
        // Leere Zeilen bleiben Datensaetze (werden spaeter uebersprungen). Die Startzeile eines
        // Datensatzes ist das Ende des vorherigen + 1, damit Zellen mit Zeilenumbruch (Alt+Enter in
        // Excel) die Nummern der folgenden Zeilen nicht verschieben.
        CSVFormat format = CSVFormat.DEFAULT.builder()
                .setDelimiter(trennzeichen)
                .setIgnoreEmptyLines(false)
                .setTrim(true)
                .get();
        try (CSVParser parser = CSVParser.parse(new StringReader(text), format)) {
            Iterator<CSVRecord> datensaetze = parser.iterator();
            Iterator<Tabellenzeile> tabelle = new Iterator<>() {
                private long ende;

                @Override
                public boolean hasNext() {
                    return datensaetze.hasNext();
                }

                @Override
                public Tabellenzeile next() {
                    long start = ende + 1;
                    CSVRecord datensatz = datensaetze.next();
                    ende = parser.getCurrentLineNumber();
                    return new Tabellenzeile(Math.toIntExact(start), datensatz.toList());
                }
            };
            return auswerten(tabelle);
        }
    }

    /** UTF-8 (BOM wird entfernt), wenn die Bytes gueltiges UTF-8 sind, sonst Windows-1252. */
    static String dekodieren(byte[] bytes) {
        if (bytes.length >= 3 && Arrays.equals(Arrays.copyOf(bytes, 3), UTF8_BOM)) {
            return new String(bytes, 3, bytes.length - 3, StandardCharsets.UTF_8);
        }
        try {
            return StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(bytes))
                    .toString();
        } catch (CharacterCodingException e) {
            return new String(bytes, WINDOWS_1252);
        }
    }

    /** {@code ;}, wenn die Kopfzeile eines enthaelt (Excel-Export in DE/CH), sonst {@code ,}. */
    static char trennzeichen(String text) {
        String kopf = text.lines().filter(z -> !z.isBlank()).findFirst().orElse("");
        return kopf.indexOf(';') >= 0 ? ';' : ',';
    }

    // ------------------------------------------------------------ gemeinsam

    private record Tabellenzeile(int nummer, List<String> zellen) {

        boolean leer() {
            return zellen.stream().allMatch(z -> z == null || z.isBlank());
        }
    }

    /** Erste nicht leere Zeile ist der Kopf; danach jede nicht leere Zeile als Rohzeile. */
    private static List<Rohzeile> auswerten(Iterator<Tabellenzeile> tabelle) {
        Map<Spalte, Integer> kopf = null;
        List<Rohzeile> rohzeilen = new ArrayList<>();
        while (tabelle.hasNext()) {
            Tabellenzeile zeile = tabelle.next();
            if (zeile.leer()) {
                continue;
            }
            if (kopf == null) {
                kopf = kopf(zeile.zellen());
                continue;
            }
            Map<Rolle, String> kreuze = new EnumMap<>(Rolle.class);
            for (Spalte spalte : Spalte.values()) {
                if (spalte.rolle != null) {
                    kreuze.put(spalte.rolle, wert(zeile, kopf, spalte));
                }
            }
            Rohzeile roh = new Rohzeile(zeile.nummer(), wert(zeile, kopf, Spalte.NAME),
                    wert(zeile, kopf, Spalte.VORNAME), wert(zeile, kopf, Spalte.EMAIL),
                    wert(zeile, kopf, Spalte.SPRACHE), kreuze);
            if (Stream.concat(Stream.of(roh.name(), roh.vorname(), roh.email(), roh.sprache()),
                    kreuze.values().stream()).allMatch(String::isEmpty)) {
                continue;
            }
            if (rohzeilen.size() == MAX_ZEILEN) {
                throw new ImportZuGrossException("Mehr als " + MAX_ZEILEN + " Datenzeilen");
            }
            rohzeilen.add(roh);
        }
        if (kopf == null) {
            throw new ImportUnlesbarException("Datei leer");
        }
        return rohzeilen;
    }

    private static Map<Spalte, Integer> kopf(List<String> zellen) {
        Map<Spalte, Integer> kopf = new EnumMap<>(Spalte.class);
        for (int i = 0; i < zellen.size(); i++) {
            int index = i;
            Spalte.zu(zellen.get(i)).ifPresent(s -> kopf.putIfAbsent(s, index));
        }
        if (kopf.size() < Spalte.values().length) {
            throw new ImportUnlesbarException("Pflichtspalte fehlt");
        }
        return kopf;
    }

    private static String wert(Tabellenzeile zeile, Map<Spalte, Integer> kopf, Spalte spalte) {
        int index = kopf.get(spalte);
        String wert = index < zeile.zellen().size() ? zeile.zellen().get(index) : null;
        return wert == null ? "" : wert.strip();
    }

    /** Ohne Leerraum (auch geschuetzte Leerzeichen und BOM) und Akzente, klein geschrieben. */
    static String normalisiereKopf(String kopf) {
        if (kopf == null) {
            return "";
        }
        String ohneLeerraum = kopf.replaceAll("[\\s\\u00A0\\uFEFF]+", "");
        return Normalizer.normalize(ohneLeerraum, Normalizer.Form.NFD).replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT);
    }
}
