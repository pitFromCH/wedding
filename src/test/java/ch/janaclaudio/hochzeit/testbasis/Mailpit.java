package ch.janaclaudio.hochzeit.testbasis;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Kleiner Client fuer die Mailpit-API ({@code /api/v1/...}) in ITs. */
public final class Mailpit {

    private final HttpClient client = HttpClient.newHttpClient();
    private final JsonMapper json = JsonMapper.builder().build();
    private final String basis;

    Mailpit(String basis) {
        this.basis = basis;
    }

    /** Loescht alle Nachrichten. */
    public void leeren() {
        senden(HttpRequest.newBuilder(URI.create(basis + "/api/v1/messages")).DELETE().build());
    }

    /** Zusammenfassungen aller Nachrichten, neueste zuerst ({@code ID}, {@code From}, {@code To}, {@code Subject}). */
    public List<JsonNode> nachrichten() {
        JsonNode antwort = json.readTree(senden(HttpRequest.newBuilder(URI.create(basis + "/api/v1/messages")).GET()
                .build()));
        List<JsonNode> liste = new ArrayList<>();
        antwort.path("messages").forEach(liste::add);
        return liste;
    }

    /** Wartet bis zu 10 s auf genau {@code anzahl} Nachrichten. */
    public List<JsonNode> warteAuf(int anzahl) {
        Instant ende = Instant.now().plus(Duration.ofSeconds(10));
        List<JsonNode> liste = nachrichten();
        while (liste.size() < anzahl && Instant.now().isBefore(ende)) {
            pause();
            liste = nachrichten();
        }
        return liste;
    }

    /** Vollstaendige Nachricht ({@code HTML}, {@code Text}, {@code From}, {@code To}, {@code Subject}, ...). */
    public JsonNode nachricht(String id) {
        return json.readTree(senden(HttpRequest.newBuilder(URI.create(basis + "/api/v1/message/" + id)).GET().build()));
    }

    /** Rohe Quelle der Nachricht (Header und MIME-Teile). */
    public String quelle(String id) {
        return senden(HttpRequest.newBuilder(URI.create(basis + "/api/v1/message/" + id + "/raw")).GET().build());
    }

    private String senden(HttpRequest anfrage) {
        try {
            HttpResponse<String> antwort = client.send(anfrage, HttpResponse.BodyHandlers.ofString());
            if (antwort.statusCode() >= 300) {
                throw new IllegalStateException("Mailpit antwortet " + antwort.statusCode());
            }
            return antwort.body();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }

    private static void pause() {
        try {
            Thread.sleep(100);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
