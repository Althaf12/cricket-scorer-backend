package com.eternivity.cricketscorer.api;

import com.eternivity.cricketscorer.TestDatabase;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Runs the whole application on a throwaway database and calls it over HTTP. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
abstract class ApiTest {

    static final String ORIGIN = "http://app.test";
    private static final String SECRET = "test-only-secret-that-is-long-enough-for-hmac-signing!!";
    private static final String DATABASE_URL = TestDatabase.start();

    static final ObjectMapper JSON = new ObjectMapper();
    final HttpClient http = HttpClient.newHttpClient();

    @LocalServerPort
    int port;

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> DATABASE_URL);
        registry.add("spring.datasource.username", () -> "root");
        registry.add("spring.datasource.password", () -> "");
        registry.add("jwt.secret", () -> SECRET);
        registry.add("app.cors.allowed-origins", () -> ORIGIN);
        registry.add("app.rate-limit.writes-per-minute", () -> 100_000);
        registry.add("spring.cloud.vault.enabled", () -> false);
    }

    record Reply(int status, JsonNode body) {
        JsonNode ok() {
            if (status / 100 != 2) throw new AssertionError("HTTP " + status + ": " + body);
            return body;
        }
    }

    /** One signed-in person, or a visitor when userId is null. */
    class Client {
        final String userId;
        String session;

        Client(String userId) {
            this.userId = userId;
        }

        HttpRequest.Builder request(String path) {
            HttpRequest.Builder b = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                    .header("Content-Type", "application/json");
            if (userId != null) b.header("Cookie", "access_token=" + token(userId));
            if (session != null) b.header("X-Scorer-Session", session);
            return b;
        }

        Reply send(HttpRequest request) {
            try {
                HttpResponse<String> r = http.send(request, HttpResponse.BodyHandlers.ofString());
                JsonNode body;
                try {
                    body = JSON.readTree(r.body());
                } catch (com.fasterxml.jackson.core.JsonProcessingException notJson) {
                    body = JSON.getNodeFactory().textNode(r.body());
                }
                return new Reply(r.statusCode(), body);
            } catch (java.io.IOException | InterruptedException ex) {
                throw new IllegalStateException(ex);
            }
        }

        Reply call(String method, String path, Object body) {
            try {
                return send(request(path).method(method, body == null ? HttpRequest.BodyPublishers.noBody()
                        : HttpRequest.BodyPublishers.ofString(JSON.writeValueAsString(body))).build());
            } catch (com.fasterxml.jackson.core.JsonProcessingException ex) {
                throw new IllegalStateException(ex);
            }
        }

        Reply get(String path) {
            return call("GET", path, null);
        }

        String create(String kind, Map<String, Object> body) {
            return call("POST", "/api/v1/" + kind, body).ok().get("id").asText();
        }
    }

    static String token(String userId) {
        return Jwts.builder().subject(userId).claim("type", "access").claim("username", userId).claim("email", userId + "@example.com")
                .expiration(new Date(System.currentTimeMillis() + 600_000))
                .signWith(Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8))).compact();
    }

    /** A match between two sides of two, where one wicket ends an innings. */
    class Game {
        final Client owner;
        final String teamA, teamB, id;
        final List<String> a = new ArrayList<>(), b = new ArrayList<>();
        long version;
        String innings;
        JsonNode view;

        Game(Client owner, int overs, Map<String, Object> extra) {
            this(owner, overs, extra, false);
        }

        /** A quick match has no players: its sides are the stand-ins the server makes up. */
        Game(Client owner, int overs, Map<String, Object> extra, boolean quick) {
            this.owner = owner;
            String tag = UUID.randomUUID().toString().substring(0, 8);
            teamA = owner.create("teams", Map.of("name", "Lions " + tag));
            teamB = owner.create("teams", Map.of("name", "Tigers " + tag));
            for (int i = 1; i <= 3 && !quick; i++) {
                a.add(owner.create("players", Map.of("fullName", "Lion " + i + " " + tag)));
                b.add(owner.create("players", Map.of("fullName", "Tiger " + i + " " + tag)));
            }
            Map<String, Object> body = new HashMap<>(Map.of("teamAId", teamA, "teamBId", teamB, "matchFormat", "CUSTOM",
                    "oversPerInnings", overs, "playersPerTeam", 3, "tossWinnerId", teamA, "tossDecision", "BAT",
                    "teamASquad", squad(a), "teamBSquad", squad(b)));
            if (quick) body.put("quick", true);
            body.putAll(extra);
            see(owner.call("POST", "/api/v1/matches", body).ok());
            id = view.at("/match/id").asText();
            if (quick) {
                view.at("/teams/0/players").forEach(p -> a.add(p.get("playerId").asText()));
                view.at("/teams/1/players").forEach(p -> b.add(p.get("playerId").asText()));
            }
            owner.session = owner.call("POST", "/api/v1/matches/" + id + "/lease", null).ok().get("sessionId").asText();
        }

        static List<Map<String, Object>> squad(List<String> ids) {
            return ids.stream().map(p -> Map.<String, Object>of("playerId", p)).toList();
        }

        JsonNode see(JsonNode reply) {
            view = reply;
            version = reply.at("/match/version").asLong();
            return reply;
        }

        String path(String tail) {
            return "/api/v1/matches/" + id + tail;
        }

        Reply start(List<String> batting, String bowler) {
            innings = UUID.randomUUID().toString();
            Reply r = owner.call("POST", path("/innings"), Map.of("expectedVersion", version, "inningsId", innings,
                    "strikerId", batting.get(0), "nonStrikerId", batting.get(1), "bowlerId", bowler));
            if (r.status() == 200) see(r.body());
            return r;
        }

        Map<String, Object> ball(String striker, String nonStriker, String bowler, int runs) {
            return new HashMap<>(Map.of("expectedVersion", version, "eventId", UUID.randomUUID().toString(),
                    "inningsId", innings, "strikerId", striker, "nonStrikerId", nonStriker, "bowlerId", bowler,
                    "batterRuns", runs, "boundary", runs == 4 || runs == 6, "extraType", "NONE"));
        }

        Reply send(Map<String, Object> ball) {
            Reply r = owner.call("POST", path("/deliveries"), ball);
            if (r.status() == 200) see(r.body());
            return r;
        }

        /** Bowls each score in turn, using whoever the server says is on strike. */
        void bowl(String bowler, int... runs) {
            for (int r : runs) {
                JsonNode now = view.get("innings").get(view.get("innings").size() - 1);
                send(ball(now.get("strikerId").asText(), now.get("nonStrikerId").asText(), bowler, r)).ok();
            }
        }

        String match(String field) {
            return view.at("/match/" + field).asText();
        }
    }
}
