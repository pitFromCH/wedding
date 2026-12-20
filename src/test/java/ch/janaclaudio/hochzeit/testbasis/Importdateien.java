package ch.janaclaudio.hochzeit.testbasis;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.stream.Collectors;
import org.dhatim.fastexcel.Workbook;
import org.dhatim.fastexcel.Worksheet;

/** Testdateien fuer den Gaeste-Import (Story 2.3): {@code .xlsx} per fastexcel, Dateien aus {@code import/}. */
public final class Importdateien {

    /** Kopfzeile in der Reihenfolge der Spezifikation. */
    public static final String[] KOPF = {"Name", "Vorname", "E-Mail", "Sprache", "Apéro", "Hochzeit", "Ferien", "Wunschliste"};

    private Importdateien() {
    }

    /**
     * Arbeitsmappe mit einem Blatt; jede Zeile ab Zeile 1. {@code null} in einer Zeile laesst die
     * ganze Zeile leer (fehlt in der Datei).
     */
    public static byte[] xlsx(String[]... zeilen) {
        ByteArrayOutputStream aus = new ByteArrayOutputStream();
        try {
            Workbook mappe = new Workbook(aus, "Test", "1.0");
            Worksheet blatt = mappe.newWorksheet("Gäste");
            for (int z = 0; z < zeilen.length; z++) {
                if (zeilen[z] == null) {
                    continue;
                }
                for (int s = 0; s < zeilen[z].length; s++) {
                    if (zeilen[z][s] != null) {
                        blatt.value(z, s, zeilen[z][s]);
                    }
                }
            }
            mappe.finish();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return aus.toByteArray();
    }

    /** CSV in UTF-8 mit {@code ;} und LF; Werte ohne Quoting (Testwerte enthalten kein {@code ;}). */
    public static byte[] csv(String[]... zeilen) {
        return Arrays.stream(zeilen)
                .map(z -> String.join(";", z))
                .collect(Collectors.joining("\n", "", "\n"))
                .getBytes(StandardCharsets.UTF_8);
    }

    /** Datei aus {@code src/test/resources/import/}. */
    public static byte[] datei(String name) {
        try (InputStream ein = Importdateien.class.getResourceAsStream("/import/" + name)) {
            if (ein == null) {
                throw new IllegalArgumentException("Testdatei fehlt: " + name);
            }
            return ein.readAllBytes();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
