package com.eternivity.cricketscorer.api;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.net.URI;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class AccountErasureApiTest extends ApiTest {

    @Autowired
    JdbcTemplate jdbc;

    private final Client visitor = new Client(null);

    private Client signedIn() {
        Client c = new Client(UUID.randomUUID().toString());
        assertThat(c.call("POST", "/api/user", Map.of("email", "asha@example.com")).status()).isEqualTo(200);
        return c;
    }

    /** A tournament and a shared match in play, plus a match, team and player the user deleted (only hidden). */
    private String fill(Client c) {
        Game g = new Game(c, 1, Map.of());
        g.start(g.a, g.b.get(0)).ok();
        g.bowl(g.b.get(0), 1, 4);
        jdbc.update("INSERT INTO cricket_team_player (team_player_id, team_id, player_id, created_at, updated_at)"
                + " VALUES (UUID(), ?, ?, NOW(), NOW())", g.teamA, g.a.get(0));
        String cup = UUID.randomUUID().toString();
        jdbc.update("INSERT INTO cricket_tournament (tournament_id, owner_id, name, status, created_at, updated_at)"
                + " VALUES (?, ?, 'Cup', 'UPCOMING', NOW(), NOW())", cup, c.userId);
        jdbc.update("INSERT INTO cricket_tournament_team (tournament_team_id, tournament_id, team_id, created_at, updated_at)"
                + " VALUES (UUID(), ?, ?, NOW(), NOW())", cup, g.teamA);
        Game hidden = new Game(c, 1, Map.of());
        c.call("DELETE", hidden.path(""), null).ok();
        c.call("DELETE", "/api/v1/teams/" + hidden.teamA, null).ok();
        c.call("DELETE", "/api/v1/players/" + hidden.a.get(0), null).ok();
        return c.call("POST", g.path("/public-link"), null).ok().get("token").asText();
    }

    @Test
    void eraseRemovesEveryRowOfThatUserAndNobodyElses() throws Exception {
        String othersLink = fill(signedIn());
        Map<String, Long> before = rows();
        Client leaving = signedIn();
        String link = fill(leaving);
        Map<String, Long> filled = rows();
        for (String table : before.keySet()) {
            assertThat(filled.get(table)).as(table + " is part of this test").isGreaterThan(before.get(table));
        }

        account("erase", leaving.userId, 204);
        assertThat(rows()).isEqualTo(before);
        assertThat(visitor.get("/api/public/matches/" + link).status()).isEqualTo(404);
        assertThat(visitor.get("/api/public/matches/" + othersLink).status()).isEqualTo(200);
        account("erase", leaving.userId, 204);
        assertThat(rows()).isEqualTo(before);
    }

    @Test
    void liveLinksStopWhileTheAccountIsClosingAndComeBackIfItIsKept() throws Exception {
        Client c = signedIn();
        String link = fill(c);
        account("pause", c.userId, 204);
        assertThat(visitor.get("/api/public/matches/" + link).status()).isEqualTo(404);
        c.call("POST", "/api/user", Map.of("email", "asha@example.com")).ok();
        assertThat(visitor.get("/api/public/matches/" + link).status()).as("a tab left open does not undo it").isEqualTo(404);
        account("resume", c.userId, 204);
        assertThat(visitor.get("/api/public/matches/" + link).status()).isEqualTo(200);
    }

    @Test
    void onlyAuthsOwnTokenForThatActionWorks() throws Exception {
        String user = signedIn().userId;
        Map<String, Long> before = rows();
        assertThat(account("erase", null)).isEqualTo(401);
        assertThat(account("erase", "nonsense")).isEqualTo(401);
        assertThat(account("erase", serviceToken(user, "access", "erase"))).as("a sign-in token").isEqualTo(401);
        assertThat(account("erase", serviceToken(user, "account_service", "pause"))).as("a token to pause").isEqualTo(401);
        assertThat(rows()).isEqualTo(before);
    }

    /** How many rows each table has, so a leftover anywhere shows, also in tables added later. */
    private Map<String, Long> rows() {
        Map<String, Long> out = new TreeMap<>();
        for (String t : jdbc.queryForList("SELECT table_name FROM information_schema.tables WHERE table_schema = DATABASE()"
                + " AND table_type = 'BASE TABLE' AND table_name <> 'flyway_schema_history'", String.class)) {
            out.put(t, jdbc.queryForObject("SELECT COUNT(*) FROM `" + t + "`", Long.class));
        }
        return out;
    }

    private static String serviceToken(String userId, String type, String action) {
        return Jwts.builder().subject(userId).claim("type", type).claim("action", action)
                .expiration(new Date(System.currentTimeMillis() + 60_000))
                .signWith(Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8))).compact();
    }

    private int account(String path, String token) throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/internal/account/" + path))
                .POST(HttpRequest.BodyPublishers.noBody());
        if (token != null) b.header("Authorization", "Bearer " + token);
        return http.send(b.build(), HttpResponse.BodyHandlers.ofString()).statusCode();
    }

    private void account(String action, String userId, int expected) throws Exception {
        assertThat(account(action, serviceToken(userId, "account_service", action))).isEqualTo(expected);
    }
}
