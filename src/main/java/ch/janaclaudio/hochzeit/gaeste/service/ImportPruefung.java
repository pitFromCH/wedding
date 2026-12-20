package ch.janaclaudio.hochzeit.gaeste.service;

import ch.janaclaudio.hochzeit.common.Rolle;
import ch.janaclaudio.hochzeit.common.Sprache;
import ch.janaclaudio.hochzeit.gaeste.service.ImportDateiLeser.Rohzeile;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Prueft Rohzeilen wie das Gast-Formular und sammelt pro Zeile alle Gruende. Name, Vorname und
 * E-Mail laufen ueber Bean Validation mit denselben Grenzen wie {@code GastFormular}; Rollen kommen
 * aus den Ankreuz-Spalten, die Sprache wird ohne Ruecksicht auf Gross-/Kleinschreibung erkannt.
 * ADMINISTRATOR wird im Import nie vergeben.
 */
final class ImportPruefung {

    private static final List<String> FELDER = List.of("name", "vorname", "email");
    private static final List<Class<?>> REGELN = List.of(NotBlank.class, Email.class, Size.class);
    /** Werte einer Ankreuz-Spalte, die als angekreuzt gelten (klein geschrieben). */
    private static final Set<String> ANGEKREUZT = Set.of("x", "ja", "1");

    /** Pflichtfelder mit den Regeln von {@code GastFormular}. */
    record Felder(
            @NotBlank @Size(max = 100) String name,
            @NotBlank @Size(max = 100) String vorname,
            @NotBlank @Email @Size(max = 254) String email) {
    }

    private final Validator validator;
    private final Predicate<String> emailVergeben;

    /**
     * @param emailVergeben ob die E-Mail in der App schon einem Konto gehoert (auch dem Admin-Konto)
     */
    ImportPruefung(Validator validator, Predicate<String> emailVergeben) {
        this.validator = validator;
        this.emailVergeben = emailVergeben;
    }

    ImportVorschau pruefen(String dateiname, List<Rohzeile> rohzeilen) {
        Map<String, Integer> ersteZeile = new HashMap<>();
        List<ImportZeile> zeilen = new ArrayList<>(rohzeilen.size());
        for (Rohzeile roh : rohzeilen) {
            zeilen.add(pruefe(roh, ersteZeile));
        }
        return new ImportVorschau(dateiname, zeilen);
    }

    private ImportZeile pruefe(Rohzeile unbereinigt, Map<String, Integer> ersteZeile) {
        Map<Rolle, String> kreuze = new EnumMap<>(Rolle.class);
        unbereinigt.kreuze().forEach((rolle, wert) -> kreuze.put(rolle, text(wert)));
        Rohzeile roh = new Rohzeile(unbereinigt.zeile(), text(unbereinigt.name()), text(unbereinigt.vorname()),
                text(unbereinigt.email()), text(unbereinigt.sprache()), kreuze);
        List<ImportFehler> fehler = new ArrayList<>(felder(roh));

        String email = normalisiereEmail(roh.email());
        if (!email.isEmpty()) {
            Integer erste = ersteZeile.putIfAbsent(email, roh.zeile());
            if (erste != null) {
                fehler.add(ImportFehler.von("email.doppelt", String.valueOf(erste)));
            }
            if (emailVergeben.test(email)) {
                fehler.add(ImportFehler.von("email.erfasst"));
            }
        }

        Set<Rolle> rollen = rollen(roh.kreuze(), fehler);

        Sprache sprache = sprache(roh.sprache());
        if (sprache == null) {
            fehler.add(ImportFehler.von("sprache", roh.sprache()));
        }
        List<Rolle> geordnet = GaesteVerwaltung.ROLLEN_REIHENFOLGE.stream().filter(rollen::contains).toList();
        return new ImportZeile(roh.zeile(), roh.name(), roh.vorname(), roh.email(), geordnet, roh.sprache(),
                sprache, fehler);
    }

    /** Name, Vorname, E-Mail; Gruende in fester Reihenfolge (Feld, dann Regel). */
    private List<ImportFehler> felder(Rohzeile roh) {
        Set<ConstraintViolation<Felder>> verstoesse = validator.validate(
                new Felder(roh.name(), roh.vorname(), roh.email()));
        return verstoesse.stream()
                .sorted(Comparator
                        .comparingInt((ConstraintViolation<Felder> v) -> FELDER.indexOf(v.getPropertyPath().toString()))
                        .thenComparingInt(v -> REGELN.indexOf(
                                v.getConstraintDescriptor().getAnnotation().annotationType())))
                .map(v -> ImportFehler.von(v.getPropertyPath() + "." + regel(v)))
                .distinct()
                .toList();
    }

    private static String regel(ConstraintViolation<?> verstoss) {
        Class<?> typ = verstoss.getConstraintDescriptor().getAnnotation().annotationType();
        if (typ == NotBlank.class) {
            return "leer";
        }
        if (typ == Email.class) {
            return "ungueltig";
        }
        return "zu-lang";
    }

    /**
     * Ankreuz-Spalten in Anzeigereihenfolge: leer = nein, {@code x}/{@code ja}/{@code 1} (ohne
     * Gross-/Kleinschreibung) = ja, sonst ein Grund je Spalte; ohne Kreuz „Rolle fehlt“.
     * ADMINISTRATOR hat keine Spalte und wird im Import nie vergeben.
     */
    private static Set<Rolle> rollen(Map<Rolle, String> kreuze, List<ImportFehler> fehler) {
        Set<Rolle> rollen = EnumSet.noneOf(Rolle.class);
        for (Rolle rolle : GaesteVerwaltung.ROLLEN_REIHENFOLGE) {
            String wert = kreuze.getOrDefault(rolle, "");
            if (wert.isEmpty()) {
                continue;
            }
            if (ANGEKREUZT.contains(wert.toLowerCase(Locale.ROOT))) {
                rollen.add(rolle);
            } else {
                fehler.add(ImportFehler.von("rolle.unklar." + rolle.name(), wert));
            }
        }
        if (rollen.isEmpty()) {
            fehler.add(ImportFehler.von("rolle.leer"));
        }
        return rollen;
    }

    /** DE/FR/IT/EN ohne Gross-/Kleinschreibung, leer ergibt DE; sonst {@code null}. */
    static Sprache sprache(String text) {
        String name = text.strip().toUpperCase(Locale.ROOT);
        if (name.isEmpty()) {
            return Sprache.STANDARD;
        }
        for (Sprache sprache : Sprache.values()) {
            if (sprache.name().equals(name)) {
                return sprache;
            }
        }
        return null;
    }

    private static String text(String wert) {
        return wert == null ? "" : wert.strip();
    }

    /** Wie {@code Konto.normalisiereEmail}: getrimmt und klein geschrieben (Locale.ROOT). */
    static String normalisiereEmail(String email) {
        return email == null ? "" : email.strip().toLowerCase(Locale.ROOT);
    }
}
