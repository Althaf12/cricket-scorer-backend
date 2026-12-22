package com.eternivity.cricketscorer.api;

import com.eternivity.cricketscorer.service.Squads;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/** A quick match: two team names and the score, with stand-in players the server makes up. */
class QuickMatchApiTest extends ApiTest {

    private final Client owner = new Client(UUID.randomUUID().toString());
    private final Client visitor = new Client(null);

    @Test
    void scoresAQuickMatchWithoutPlayers() {
        Game g = new Game(owner, 1, Map.of(), true);
        assertTrue(g.view.at("/match/quick").asBoolean());
        JsonNode lions = g.view.at("/teams/0/players");
        assertEquals(List.of("Player 1", "Player 2", "Player 3"), names(lions));
        for (int n = 1; n <= 3; n++) {
            assertEquals(Squads.standIn(UUID.fromString(g.id), UUID.fromString(g.teamA), n).toString(), g.a.get(n - 1));
        }

        g.start(g.a, g.b.get(0)).ok();
        g.bowl(g.b.get(0), 1, 4, 0, 0, 2, 1);
        assertEquals("COMPLETED", g.view.at("/innings/0/status").asText());
        g.start(g.b, g.a.get(0)).ok();
        g.bowl(g.a.get(0), 6, 2, 1);
        assertEquals("COMPLETED", g.match("status"));
        assertFalse(g.match("matchResult").isBlank());

        JsonNode again = owner.get(g.path("")).ok();
        assertEquals(g.a, ids(again.at("/teams/0/players")));
        String token = owner.call("POST", g.path("/public-link"), null).ok().get("token").asText();
        JsonNode seen = visitor.get("/api/public/matches/" + token).ok();
        assertEquals(List.of("Player 1", "Player 2", "Player 3"), names(seen.at("/teams/1/players")));
        assertEquals(g.view.at("/innings/1/totalRuns"), seen.at("/innings/1/totalRuns"));
    }

    @Test
    void quickMatchesStayOutOfPlayerStats() {
        Game full = new Game(owner, 1, Map.of());
        full.start(full.a, full.b.get(0)).ok();
        full.bowl(full.b.get(0), 4);
        Game quick = new Game(owner, 1, Map.of(), true);
        quick.start(quick.a, quick.b.get(0)).ok();
        quick.bowl(quick.b.get(0), 6);
        JsonNode stats = owner.get("/api/v1/players/" + full.a.get(0) + "/stats").ok();
        assertEquals(1, stats.get("matches").asInt());
        assertEquals(404, owner.get("/api/v1/players/" + quick.a.get(0) + "/stats").status());
    }

    @Test
    void refusesSquadsOrATournamentOnAQuickMatch() {
        Game full = new Game(owner, 1, Map.of());
        Map<String, Object> body = request(full, Map.of("quick", true));
        assertEquals(400, owner.call("POST", "/api/v1/matches", body).status());

        String cup = owner.create("tournaments", Map.of("name", "Cup " + UUID.randomUUID().toString().substring(0, 8)));
        Map<String, Object> inCup = request(full, Map.of("quick", true, "tournamentId", cup));
        inCup.put("teamASquad", List.of());
        inCup.put("teamBSquad", List.of());
        assertEquals(400, owner.call("POST", "/api/v1/matches", inCup).status());

        assertEquals(400, owner.call("PUT", full.path(""), request(full, Map.of("quick", true))).status());
        Game quick = new Game(owner, 1, Map.of(), true);
        Map<String, Object> toFull = request(quick, Map.of("quick", false));
        toFull.put("teamASquad", List.of());
        toFull.put("teamBSquad", List.of());
        assertEquals(400, owner.call("PUT", quick.path(""), toFull).status());
    }

    @Test
    void editingAPlannedQuickMatchKeepsItQuick() {
        Game quick = new Game(owner, 1, Map.of(), true);
        Map<String, Object> body = request(quick, Map.of("quick", true, "oversPerInnings", 5, "maxOversPerBowler", 2));
        body.put("teamASquad", List.of());
        body.put("teamBSquad", List.of());
        JsonNode edited = owner.call("PUT", quick.path(""), body).ok();
        assertTrue(edited.at("/match/quick").asBoolean());
        assertEquals(5, edited.at("/match/oversPerInnings").asInt());
        assertTrue(edited.at("/match/maxOversPerBowler").isNull());
        assertEquals(quick.a, ids(edited.at("/teams/0/players")));
    }

    private static Map<String, Object> request(Game g, Map<String, Object> extra) {
        Map<String, Object> body = new HashMap<>(Map.of("teamAId", g.teamA, "teamBId", g.teamB, "matchFormat", "CUSTOM",
                "oversPerInnings", 1, "playersPerTeam", 3, "tossWinnerId", g.teamA, "tossDecision", "BAT",
                "teamASquad", Game.squad(g.a), "teamBSquad", Game.squad(g.b)));
        body.putAll(extra);
        return body;
    }

    private static List<String> names(JsonNode players) {
        List<String> out = new ArrayList<>();
        players.forEach(p -> out.add(p.get("name").asText()));
        return out;
    }

    private static List<String> ids(JsonNode players) {
        List<String> out = new ArrayList<>();
        players.forEach(p -> out.add(p.get("playerId").asText()));
        return out;
    }
}
