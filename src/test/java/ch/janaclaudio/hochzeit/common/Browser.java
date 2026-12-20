package ch.janaclaudio.hochzeit.common;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Kleiner HTTP-Client fuer ITs mit eigenem Cookie-Speicher (folgt keinen Redirects): merkt sich
 * jedes {@code Set-Cookie}, loescht bei {@code Max-Age=0} und schickt die Cookies mit. Oeffentlich,
 * damit auch ITs der Fachbereiche ihn nutzen.
 */
public final class Browser {

    private static final Pattern CSRF = Pattern.compile("name=\"_csrf\" value=\"([^\"]+)\"");

    private final HttpClient client;
    private final String basis;
    private final Map<String, String> cookies = new LinkedHashMap<>();

    /** @param basis Schema, Host, Port und Kontextpfad ohne abschliessenden Schraegstrich */
    Browser(HttpClient client, String basis) {
        this.client = client;
        this.basis = basis;
    }

    public static Browser http(int port, String kontext) {
        return new Browser(HttpClient.newHttpClient(), "http://127.0.0.1:" + port + kontext);
    }

    public void setzeCookie(String name, String wert) {
        cookies.put(name, wert);
    }

    public Optional<String> cookie(String name) {
        return Optional.ofNullable(cookies.get(name));
    }

    public HttpResponse<String> get(String pfad, String... header) throws IOException, InterruptedException {
        return senden(anfrage(pfad, header).GET());
    }

    public HttpResponse<String> post(String pfad, Map<String, String> formular, String... header)
            throws IOException, InterruptedException {
        return post(pfad, List.copyOf(formular.entrySet()), header);
    }

    /** Formular mit mehrfachen Feldern (z. B. Checkboxen gleichen Namens), in der gegebenen Reihenfolge. */
    public HttpResponse<String> post(String pfad, List<Map.Entry<String, String>> felder, String... header)
            throws IOException, InterruptedException {
        String body = felder.stream()
                .map(e -> URLEncoder.encode(e.getKey(), StandardCharsets.UTF_8) + "="
                        + URLEncoder.encode(e.getValue(), StandardCharsets.UTF_8))
                .collect(Collectors.joining("&"));
        return senden(anfrage(pfad, header)
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(body)));
    }

    /**
     * Multipart-Formular ({@code multipart/form-data}) wie aus dem Browser: zuerst die Datei, danach
     * die Textfelder (Thymeleaf setzt das versteckte CSRF-Feld ans Ende des Formulars).
     */
    public HttpResponse<String> postDatei(String pfad, String dateiFeld, String dateiname, byte[] inhalt,
            Map<String, String> felder) throws IOException, InterruptedException {
        String grenze = "----Grenze" + System.nanoTime();
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        body.writeBytes(("--" + grenze + "\r\nContent-Disposition: form-data; name=\"" + dateiFeld
                + "\"; filename=\"" + dateiname + "\"\r\nContent-Type: application/octet-stream\r\n\r\n")
                .getBytes(StandardCharsets.UTF_8));
        body.writeBytes(inhalt);
        body.writeBytes("\r\n".getBytes(StandardCharsets.UTF_8));
        for (Map.Entry<String, String> feld : felder.entrySet()) {
            body.writeBytes(("--" + grenze + "\r\nContent-Disposition: form-data; name=\"" + feld.getKey()
                    + "\"\r\n\r\n" + feld.getValue() + "\r\n").getBytes(StandardCharsets.UTF_8));
        }
        body.writeBytes(("--" + grenze + "--\r\n").getBytes(StandardCharsets.UTF_8));
        return senden(anfrage(pfad)
                .header("Content-Type", "multipart/form-data; boundary=" + grenze)
                .POST(HttpRequest.BodyPublishers.ofByteArray(body.toByteArray())));
    }

    private HttpRequest.Builder anfrage(String pfad, String... header) {
        HttpRequest.Builder anfrage = HttpRequest.newBuilder(URI.create(basis + pfad))
                .header("Accept", "text/html,*/*")
                .header("Accept-Language", "de");
        if (!cookies.isEmpty()) {
            anfrage.header("Cookie", cookies.entrySet().stream()
                    .map(e -> e.getKey() + "=" + e.getValue())
                    .collect(Collectors.joining("; ")));
        }
        for (int i = 0; i < header.length; i += 2) {
            anfrage.setHeader(header[i], header[i + 1]);
        }
        return anfrage;
    }

    private HttpResponse<String> senden(HttpRequest.Builder anfrage) throws IOException, InterruptedException {
        HttpResponse<String> antwort = client.send(anfrage.build(), HttpResponse.BodyHandlers.ofString());
        for (String gesetzt : antwort.headers().allValues("Set-Cookie")) {
            String paar = gesetzt.split(";", 2)[0];
            int gleich = paar.indexOf('=');
            String name = paar.substring(0, gleich);
            if (gesetzt.contains("Max-Age=0")) {
                cookies.remove(name);
            } else {
                cookies.put(name, paar.substring(gleich + 1));
            }
        }
        return antwort;
    }

    // ------------------------------------------------------------- Auswertung

    public static String csrf(HttpResponse<String> antwort) {
        Matcher m = CSRF.matcher(antwort.body());
        assertThat(m.find()).as("CSRF-Token im Formular").isTrue();
        return m.group(1);
    }

    public static String ort(HttpResponse<String> antwort) {
        return antwort.headers().firstValue("Location").orElseThrow(() -> new AssertionError("Location fehlt"));
    }

    /** Vollstaendiges {@code Set-Cookie} fuer {@code name}. */
    public static String setCookie(HttpResponse<String> antwort, String name) {
        return gesetzteCookies(antwort, name).stream()
                .findFirst()
                .orElseThrow(() -> new AssertionError("Set-Cookie " + name + " fehlt"));
    }

    public static List<String> gesetzteCookies(HttpResponse<String> antwort, String name) {
        return antwort.headers().allValues("Set-Cookie").stream().filter(c -> c.startsWith(name + "=")).toList();
    }
}
