package com.dutchblitzscorer.web;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

import static org.junit.jupiter.api.Assertions.*;

/** Starts the actual monolith and checks static assets, REST wiring and JSON settings. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class LiveApplicationTest {
    @LocalServerPort private int port;
    @Autowired private ObjectMapper mapper;
    private final HttpClient client = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5)).build();

    private HttpResponse<String> send(String method, String path, String body) throws Exception {
        var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
                .timeout(Duration.ofSeconds(10));
        if (body != null) request.header("Content-Type", "application/json");
        return client.send(request.method(method, body == null
                        ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body)).build(),
                HttpResponse.BodyHandlers.ofString());
    }

    private JsonNode json(String method, String path, String body, int expected) throws Exception {
        var response = send(method, path, body);
        assertEquals(expected, response.statusCode(), response.body());
        return mapper.readTree(response.body());
    }

    private String scores(int a, int b) {
        return "{\"scores\":[{\"playerId\":1,\"score\":%d},{\"playerId\":2,\"score\":%d}]}".formatted(a,b);
    }

    @Test void staticAssetsAndGameLifecycleThroughActualHttpServer() throws Exception {
        for (String path : new String[]{"/", "/style.css", "/app.js", "/icons/green-pump.svg",
                "/icons/blue-plow.svg", "/icons/red-buggy.svg", "/icons/yellow-bucket.svg"}) {
            var response = send("GET", path, null);
            assertEquals(200, response.statusCode(), path);
            assertFalse(response.body().isBlank(), path);
            if (path.equals("/")) assertTrue(response.body().contains("DutchBlitzScorer"));
        }
        String game = "/api/game", rounds = game + "/rounds";
        json("GET", game, null, 404);
        var created = json("POST", game, "{\"names\":[\"Alice\",\"Bob\"]}", 201);
        assertEquals(0, created.path("totals").path("1").asLong());
        assertEquals("GREEN_PUMP", created.path("players").get(0).path("card").asText());
        json("POST", rounds, scores(70,70), 200);
        var finished = json("POST", rounds, scores(5,5), 200);
        assertEquals("COMPLETED", finished.path("status").asText());
        assertEquals(2, finished.path("winnerIds").size());
        json("POST", rounds, scores(1,1), 409);
        // Exercise the real Jackson configuration, not a separately configured test mapper.
        json("PUT", rounds + "/1", scores(60,60) + " {}", 400);
        json("PUT", rounds + "/1", scores(60,60).replace("\"score\":60", "\"score\":60,\"score\":1"), 400);
        json("PUT", rounds + "/1", scores(60,60).replace("\"score\":60", "\"score\":60.5"), 400);
        assertEquals(finished, json("GET", game, null, 200));
        var reopened = json("PUT", rounds + "/1", scores(60,60), 200);
        assertEquals("ACTIVE", reopened.path("status").asText());
        assertEquals(65, reopened.path("totals").path("1").asLong());
        var deleted = json("DELETE", rounds + "/1", null, 200);
        assertEquals(1, deleted.path("rounds").size());
        assertEquals(1, deleted.path("rounds").get(0).path("number").asInt());
        assertEquals(5, deleted.path("totals").path("1").asLong());
        json("DELETE", rounds + "/last", null, 200);
        assertEquals(0, json("GET", game, null, 200).path("rounds").size());
    }
}
