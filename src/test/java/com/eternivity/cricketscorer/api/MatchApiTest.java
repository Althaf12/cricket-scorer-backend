package com.eternivity.cricketscorer.api;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;

import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.*;
import java.util.concurrent.*;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

class MatchApiTest extends ApiTest {

    private final Client owner = new Client(id());
    private final Client stranger = new Client(id());
    private final Client visitor = new Client(null);

    @Test
    void playsAMatchToAResultAndReopensItOnUndo() {
        Game g = new Game(owner, 1, Map.of());
        g.start(g.a, g.b.get(0)).ok();
        g.bowl(g.b.get(0), 1, 4, 0, 0, 2, 1);
        assertEquals("COMPLETED", g.view.at("/innings/0/status").asText());
        g.start(g.b, g.a.get(0)).ok();
        assertEquals(9, g.view.at("/innings/1/target").asInt());
        g.bowl(g.a.get(0), 6, 2);
        assertEquals("ONGOING", g.match("status"));
        g.bowl(g.a.get(0), 1);
        assertEquals("COMPLETED", g.match("status"));
        assertEquals("WICKETS", g.match("resultType"));
        assertEquals(g.teamB, g.match("winnerTeamId"));
        assertTrue(g.match("matchResult").endsWith("won by 2 wickets"));

        String last = g.view.at("/innings/1/deliveries/2/eventId").asText();
        g.see(owner.call("POST", g.path("/undo"), Map.of("expectedVersion", g.version, "eventId", last)).ok());
        assertEquals("ONGOING", g.match("status"));
        assertEquals(8, g.view.at("/innings/1/totalRuns").asInt());
        // What was returned is what was stored.
        assertEquals(g.view, owner.get(g.path("")).ok());
    }

    @Test
    void decidesATieWithASuperOver() {
        Game g = new Game(owner, 1, Map.of("superOverEnabled", true));
        g.start(g.a, g.b.get(0)).ok();
        g.bowl(g.b.get(0), 0, 0, 0, 0, 0, 4);
        g.start(g.b, g.a.get(0)).ok();
        g.bowl(g.a.get(0), 0, 0, 0, 0, 0, 4);
        assertEquals("ONGOING", g.match("status"));
        g.start(g.b, g.a.get(0)).ok();
        assertTrue(g.view.at("/innings/2/superOver").asBoolean());
        g.bowl(g.a.get(0), 0, 0, 0, 0, 0, 1);
        g.start(g.a, g.b.get(0)).ok();
        g.bowl(g.b.get(0), 6);
        assertEquals("SUPER_OVER", g.match("resultType"));
        assertEquals(g.teamA, g.match("winnerTeamId"));
    }

    @Test
    void lastBatterCarriesOnAlone() {
        Game g = new Game(owner, 2, Map.of("lastManStands", true));
        assertTrue(g.view.at("/match/lastManStands").asBoolean());
        g.start(g.a, g.b.get(0)).ok();
        g.send(out(g, g.a.get(0), g.a.get(1))).ok();
        assertEquals(422, g.send(alone(g, g.a.get(1))).status(), "two are still in");
        g.send(out(g, g.a.get(2), g.a.get(1))).ok();

        assertEquals("ONGOING", g.view.at("/innings/0/status").asText());
        assertEquals(g.a.get(1), g.view.at("/innings/0/strikerId").asText());
        assertTrue(g.view.at("/innings/0/nonStrikerId").isNull());
        g.send(alone(g, g.a.get(1))).ok();
        assertEquals(g.a.get(1), g.view.at("/innings/0/strikerId").asText(), "keeps the strike after a single");
        assertTrue(g.view.at("/innings/0/deliveries/2/nonStrikerId").isNull());

        Map<String, Object> last = alone(g, g.a.get(1));
        last.putAll(Map.of("batterRuns", 0, "dismissalType", "BOWLED", "dismissedPlayerId", g.a.get(1)));
        g.send(last).ok();
        assertEquals("COMPLETED", g.view.at("/innings/0/status").asText());
        assertEquals(3, g.view.at("/innings/0/wicketsLost").asInt());

        g.see(owner.call("POST", g.path("/undo"), Map.of("expectedVersion", g.version, "eventId", last.get("eventId"))).ok());
        assertEquals("ONGOING", g.view.at("/innings/0/status").asText());
        assertTrue(g.view.at("/innings/0/nonStrikerId").isNull());
        g.see(owner.call("PUT", g.path("/on-field"), Map.of("expectedVersion", g.version,
                "strikerId", g.a.get(1), "bowlerId", g.b.get(0))).ok());
    }

    @Test
    void lastBatterCanBeDecidedAtTheEndOfTheFirstInnings() {
        Game g = new Game(owner, 2, Map.of());
        g.start(g.a, g.b.get(0)).ok();
        g.send(out(g, g.a.get(0), g.a.get(1))).ok();
        g.send(out(g, g.a.get(2), g.a.get(1))).ok();
        assertEquals("COMPLETED", g.view.at("/innings/0/status").asText());

        lastBatter(g, true).ok();
        assertEquals("ONGOING", g.view.at("/innings/0/status").asText());
        assertEquals(g.a.get(1), g.view.at("/innings/0/strikerId").asText());
        assertEquals(g.b.get(0), g.view.at("/innings/0/bowlerId").asText());
        long version = g.version;
        lastBatter(g, true).ok();
        assertEquals(version, g.version, "repeating it changes nothing");

        lastBatter(g, false).ok();
        assertEquals("COMPLETED", g.view.at("/innings/0/status").asText());
        lastBatter(g, true).ok();
        g.send(alone(g, g.a.get(1))).ok();
        assertEquals(422, lastBatter(g, false).status(), "too late once a ball is bowled");

        owner.call("POST", g.path("/innings/end"), Map.of("expectedVersion", g.version)).ok();
        g.see(owner.get(g.path("")).ok());
        g.start(g.b, g.a.get(0)).ok();
        assertTrue(g.view.at("/innings/1/lastManStands").asBoolean());
        assertEquals(422, lastBatter(g, false).status(), "the first innings settled it");
        g.see(owner.call("POST", g.path("/undo"), Map.of("expectedVersion", g.version)).ok());
        lastBatter(g, true).ok();
        assertEquals(1, g.view.at("/innings").size());
    }

    private Reply lastBatter(Game g, boolean playsOn) {
        Reply r = owner.call("PUT", g.path("/last-batter"), Map.of("expectedVersion", g.version, "playsOn", playsOn));
        if (r.status() == 200) g.see(r.body());
        return r;
    }

    @Test
    void oversCanBeChangedUntilTheSecondInnings() {
        Game g = new Game(owner, 2, Map.of("maxOversPerBowler", 1));
        overs(g, 3, 1).ok();
        assertEquals(3, g.view.at("/match/oversPerInnings").asInt(), "before play too");
        g.start(g.a, g.b.get(0)).ok();
        g.bowl(g.b.get(0), 1, 0, 0, 0, 0, 0);
        g.bowl(g.b.get(1), 1, 0, 0);
        assertEquals(422, overs(g, 1, 1).status(), "more were already bowled");
        assertEquals(422, overs(g, 4, 1).status(), "three bowlers cannot bowl four");
        assertEquals(400, overs(g, 51, 50).status());
        assertEquals(g.view, owner.get(g.path("")).ok());

        overs(g, 2, 1).ok();
        assertEquals("ONGOING", g.view.at("/innings/0/status").asText());
        assertEquals(g.b.get(1), g.view.at("/innings/0/bowlerId").asText(), "whoever is on keeps their place");
        long version = g.version;
        overs(g, 2, 1).ok();
        assertEquals(version, g.version, "repeating it changes nothing");
        g.bowl(g.b.get(1), 0, 0, 0);
        assertEquals("COMPLETED", g.view.at("/innings/0/status").asText());

        overs(g, 4, 2).ok();
        assertEquals("ONGOING", g.view.at("/innings/0/status").asText(), "goes on with more overs");
        g.see(owner.call("PUT", g.path("/on-field"), Map.of("expectedVersion", g.version, "strikerId", g.a.get(0),
                "nonStrikerId", g.a.get(1), "bowlerId", g.b.get(0))).ok());
        overs(g, 3, null).ok();
        assertTrue(g.view.at("/match/maxOversPerBowler").isNull(), "the limit can go");
        overs(g, 3, 1).ok();
        assertTrue(g.view.at("/innings/0/bowlerId").isNull(), "has no overs left under the new limit");
        overs(g, 2, 1).ok();
        assertEquals("COMPLETED", g.view.at("/innings/0/status").asText(), "ends when cut to what was bowled");
        g.start(g.b, g.a.get(0)).ok();
        assertEquals(422, overs(g, 3, 1).status());
        g.bowl(g.a.get(0), 0, 0, 0, 0, 0, 0);
        g.bowl(g.a.get(1), 0, 0, 0, 0, 0, 0);
        assertEquals("COMPLETED", g.match("status"), "the second innings has the new length");
    }

    private Reply overs(Game g, int overs, Integer limit) {
        Map<String, Object> body = new HashMap<>(Map.of("expectedVersion", g.version, "overs", overs));
        if (limit != null) body.put("maxOversPerBowler", limit);
        Reply r = owner.call("PUT", g.path("/overs"), body);
        if (r.status() == 200) g.see(r.body());
        return r;
    }

    @Test
    void bothBattersCanGoOffAndComeBack() {
        Game g = new Game(owner, 2, Map.of());
        g.start(g.a, g.b.get(0)).ok();
        g.bowl(g.b.get(0), 4);
        g.send(off(g, g.a.get(0), g.a.get(1), g.a.get(0))).ok();
        assertTrue(g.view.at("/innings/0/strikerId").isNull());
        g.send(off(g, g.a.get(2), g.a.get(1), g.a.get(1))).ok();
        g.see(owner.call("PUT", g.path("/on-field"), Map.of("expectedVersion", g.version, "strikerId", g.a.get(2),
                "nonStrikerId", g.a.get(0), "bowlerId", g.b.get(0))).ok());
        assertEquals(0, g.view.at("/innings/0/wicketsLost").asInt());
        assertEquals(1, g.view.at("/innings/0/legalBalls").asInt());
        g.send(g.ball(g.a.get(2), g.a.get(0), g.b.get(0), 1)).ok();
        assertEquals(g.a.get(0), g.view.at("/innings/0/strikerId").asText());
    }

    private static Map<String, Object> off(Game g, String striker, String partner, String leaving) {
        Map<String, Object> ball = g.ball(striker, partner, g.b.get(0), 0);
        ball.putAll(Map.of("dismissalType", "RETIRED_HURT", "dismissedPlayerId", leaving));
        return ball;
    }

    private static Map<String, Object> alone(Game g, String batter) {
        Map<String, Object> ball = g.ball(batter, "", g.b.get(0), 1);
        ball.remove("nonStrikerId");
        return ball;
    }

    private static Map<String, Object> out(Game g, String striker, String partner) {
        Map<String, Object> ball = g.ball(striker, partner, g.b.get(0), 0);
        ball.putAll(Map.of("dismissalType", "BOWLED", "dismissedPlayerId", striker));
        return ball;
    }

    @Test
    void keepsStrangersOut() {
        Game g = new Game(owner, 1, Map.of());
        stranger.session = owner.session;
        assertEquals(404, stranger.get(g.path("")).status());
        assertEquals(404, stranger.call("POST", g.path("/lease?takeOver=true"), null).status());
        assertEquals(404, stranger.call("POST", g.path("/public-link"), null).status());
        assertEquals(404, stranger.call("DELETE", g.path(""), null).status());
        assertEquals(404, stranger.get("/api/v1/teams/" + g.teamA).status());
        assertEquals(404, stranger.get("/api/v1/players/" + g.a.get(0) + "/stats").status());
        assertEquals(409, stranger.call("POST", g.path("/innings"), Map.of("expectedVersion", g.version,
                "inningsId", UUID.randomUUID(), "strikerId", g.a.get(0), "nonStrikerId", g.a.get(1),
                "bowlerId", g.b.get(0))).status());
        assertEquals(0, stranger.get("/api/v1/matches").ok().size());
        assertEquals(401, visitor.get(g.path("")).status());
        // Someone else's teams and players cannot be used in a match either.
        assertEquals(404, stranger.call("POST", "/api/v1/matches", Map.of("teamAId", g.teamA, "teamBId", g.teamB,
                "matchFormat", "CUSTOM", "oversPerInnings", 1, "playersPerTeam", 2)).status());
    }

    @Test
    void oneOfManySimultaneousBallsWins() throws Exception {
        Game g = new Game(owner, 5, Map.of());
        g.start(g.a, g.b.get(0)).ok();
        List<Map<String, Object>> balls = IntStream.range(0, 8)
                .mapToObj(i -> g.ball(g.a.get(0), g.a.get(1), g.b.get(0), 1)).toList();
        ExecutorService pool = Executors.newFixedThreadPool(8);
        try {
            List<Integer> statuses = new ArrayList<>();
            for (Future<Reply> f : pool.invokeAll(balls.stream()
                    .map(b -> (Callable<Reply>) () -> owner.call("POST", g.path("/deliveries"), b)).toList())) {
                statuses.add(f.get().status());
            }
            assertEquals(1, Collections.frequency(statuses, 200));
            assertEquals(7, Collections.frequency(statuses, 409));
        } finally {
            pool.shutdown();
        }
        assertEquals(1, owner.get(g.path("")).ok().at("/innings/0/totalRuns").asInt());
    }

    @Test
    void repeatedCallsChangeNothing() {
        Game g = new Game(owner, 5, Map.of());
        g.start(g.a, g.b.get(0)).ok();
        Map<String, Object> ball = g.ball(g.a.get(0), g.a.get(1), g.b.get(0), 4);
        JsonNode first = g.send(ball).ok();
        assertEquals(first, g.send(ball).ok());
        Map<String, Object> undo = Map.of("expectedVersion", g.version, "eventId", ball.get("eventId"));
        JsonNode undone = owner.call("POST", g.path("/undo"), undo).ok();
        assertEquals(0, undone.at("/innings/0/totalRuns").asInt());
        assertEquals(undone, owner.call("POST", g.path("/undo"), undo).ok());
    }

    @Test
    void rejectsIllegalBallsAndUnsafeEdits() {
        Game g = new Game(owner, 2, Map.of());
        assertEquals(422, g.start(g.b, g.a.get(0)).status(), "wrong side batting");
        g.start(g.a, g.b.get(0)).ok();
        g.bowl(g.b.get(0), 1, 1, 1, 1, 1, 1);
        assertEquals(422, g.send(g.ball(g.a.get(0), g.a.get(1), g.b.get(0), 0)).status(), "two overs in a row");
        g.bowl(g.b.get(1), 0);

        // Correcting runs recalculates the total without touching later balls.
        JsonNode first = g.view.at("/innings/0/deliveries/0");
        Map<String, Object> edit = g.ball(g.a.get(0), g.a.get(1), g.b.get(0), 4);
        g.see(owner.call("PUT", g.path("/deliveries/" + first.get("eventId").asText()), edit).ok());
        assertEquals(9, g.view.at("/innings/0/totalRuns").asInt());

        // Making someone out who kept batting afterwards is impossible.
        edit = g.ball(g.a.get(0), g.a.get(1), g.b.get(0), 0);
        edit.put("dismissalType", "BOWLED");
        edit.put("dismissedPlayerId", g.a.get(0));
        assertEquals(422, owner.call("PUT", g.path("/deliveries/" + first.get("eventId").asText()), edit).status());
        assertEquals(g.view, owner.get(g.path("")).ok());
    }

    @Test
    void onlyOneDeviceScoresAtATime() {
        Game g = new Game(owner, 1, Map.of());
        assertEquals(409, owner.call("POST", g.path("/lease"), null).status());
        Client phone = new Client(owner.userId);
        phone.session = phone.call("POST", g.path("/lease?takeOver=true"), null).ok().get("sessionId").asText();
        assertEquals(409, g.start(g.a, g.b.get(0)).status());
        assertEquals(204, phone.call("PUT", g.path("/lease"), null).status());
        owner.session = null;
        assertEquals(400, g.start(g.a, g.b.get(0)).status());
    }

    @Test
    void sharesALiveLinkThatStreamsChanges() throws Exception {
        Game g = new Game(owner, 1, Map.of());
        assertTrue(owner.get(g.path("/public-link")).ok().get("token").isNull());
        String token = owner.call("POST", g.path("/public-link"), null).ok().get("token").asText();
        assertEquals(token, owner.call("POST", g.path("/public-link"), null).ok().get("token").asText());
        JsonNode seen = visitor.get("/api/public/matches/" + token).ok();
        assertEquals(g.id, seen.at("/match/id").asText());
        assertFalse(seen.toString().contains(owner.userId));

        BlockingQueue<String> versions = new LinkedBlockingQueue<>();
        CompletableFuture<Void> stream = http.sendAsync(
                visitor.request("/api/public/matches/" + token + "/stream").GET().build(),
                HttpResponse.BodyHandlers.ofLines()).thenAcceptAsync(r ->
                // As EventSource does: drop "data:" and one optional space after it
                r.body().filter(l -> l.startsWith("data:")).forEach(l -> versions.add(l.substring(5).replaceFirst("^ ", ""))));
        assertEquals(String.valueOf(g.version), versions.poll(10, TimeUnit.SECONDS));
        g.start(g.a, g.b.get(0)).ok();
        assertEquals(String.valueOf(g.version), versions.poll(10, TimeUnit.SECONDS));
        stream.cancel(true);

        String fresh = owner.call("POST", g.path("/public-link?fresh=true"), null).ok().get("token").asText();
        assertNotEquals(token, fresh);
        assertEquals(404, visitor.get("/api/public/matches/" + token).status());
        assertEquals(200, visitor.get("/api/public/matches/" + fresh).status());
        owner.call("DELETE", g.path("/public-link"), null).ok();
        assertEquals(404, visitor.get("/api/public/matches/" + fresh).status());
        assertNotEquals(fresh, owner.call("POST", g.path("/public-link"), null).ok().get("token").asText());
    }

    @Test
    void matchesShowEachPlayersCurrentName() {
        Game g = new Game(owner, 1, Map.of());
        g.start(g.a, g.b.get(0)).ok();
        String renamed = g.a.get(0), gone = g.a.get(1);
        owner.call("PUT", "/api/v1/players/" + renamed, Map.of("fullName", "Renamed Batter")).ok();
        owner.call("DELETE", "/api/v1/players/" + gone, null);

        JsonNode squad = owner.get(g.path("")).ok().at("/teams/0/players");
        assertEquals("Renamed Batter", squad.get(0).get("name").asText());
        assertTrue(squad.get(1).get("name").asText().startsWith("Lion 2 "), "a deleted player keeps their last name");

        owner.call("PUT", "/api/v1/players/" + renamed, Map.of("fullName", "Renamed Batter", "displayName", "R. Batter")).ok();
        String token = owner.call("POST", g.path("/public-link"), null).ok().get("token").asText();
        assertEquals("R. Batter", visitor.get("/api/public/matches/" + token).ok().at("/teams/0/players/0/name").asText());
    }

    @Test
    void refusesOtherOriginsAndBadInput() {
        HttpRequest.BodyPublisher body = HttpRequest.BodyPublishers.ofString("{\"name\":\"Evil\"}");
        assertEquals(403, owner.send(owner.request("/api/v1/teams").header("Origin", "http://evil.test").POST(body).build()).status());
        assertEquals(201, owner.send(owner.request("/api/v1/teams").header("Origin", ORIGIN).POST(body).build()).status());
        assertTrue(owner.call("POST", "/api/v1/teams", Map.of("name", "evil")).body().get("message").asText().contains("already"));
        assertEquals(400, owner.call("POST", "/api/v1/teams", Map.of("name", " ")).status());
        assertEquals(400, owner.call("POST", "/api/v1/teams", "not an object").status());
        assertEquals(400, owner.get("/api/v1/teams/not-a-uuid").status());
        assertEquals(404, owner.get("/api/v1/nothing-here").status());
        assertEquals(405, owner.call("DELETE", "/api/v1/teams", null).status());
        assertEquals(400, owner.call("PUT", "/api/v1/teams/" + owner.create("teams", Map.of("name", "T")) + "/players",
                List.of(Map.of("captain", true))).status());
    }

    @Test
    void deletedNamesCanBeUsedAgain() {
        for (String kind : List.of("teams", "tournaments")) {
            String id = owner.create(kind, Map.of("name", "Phoenix"));
            owner.call("DELETE", "/api/v1/" + kind + "/" + id, null).ok();
            assertNotEquals(id, owner.create(kind, Map.of("name", "Phoenix")));
        }
    }

    @Test
    void recordsTheVisitOfTheTokenOwnerOnly() {
        JsonNode r = owner.call("POST", "/api/user", Map.of("email", "someone@example.com", "userId", "other")).ok();
        assertEquals(owner.userId, r.get("userId").asText());
        assertEquals(200, owner.call("POST", "/api/user", Map.of("email", "new@example.com")).status());
    }

    @Test
    void buildsStandingsAndPlayerStats() {
        String cup = owner.create("tournaments", Map.of("name", "Cup"));
        Game g = new Game(owner, 1, Map.of("tournamentId", cup));
        owner.call("PUT", "/api/v1/tournaments/" + cup + "/teams", List.of(g.teamA, g.teamB)).ok();
        g.start(g.a, g.b.get(0)).ok();
        g.bowl(g.b.get(0), 4, 6, 0, 0, 0, 0);
        g.start(g.b, g.a.get(0)).ok();
        g.bowl(g.a.get(0), 0, 0, 0, 0, 0, 4);

        JsonNode table = owner.get("/api/v1/tournaments/" + cup + "/standings").ok();
        assertEquals(g.teamA, table.at("/0/teamId").asText());
        assertEquals(2, table.at("/0/points").asInt());
        assertEquals(6.0, table.at("/0/netRunRate").asDouble(), 0.001);
        assertEquals(-6.0, table.at("/1/netRunRate").asDouble(), 0.001);

        JsonNode stats = owner.get("/api/v1/players/" + g.a.get(0) + "/stats").ok();
        assertEquals(10, stats.at("/batting/runs").asInt());
        assertTrue(stats.at("/batting/average").isNull(), "never out");
        assertEquals(166.67, stats.at("/batting/strikeRate").asDouble());
        assertEquals(4.0, stats.at("/bowling/economy").asDouble());
        assertEquals(1, stats.get("recent").size());
    }

    @Test
    void importsGuestDataOnce() {
        String p1 = id(), p2 = id(), p3 = id(), p4 = id(), t1 = id(), t2 = id(), match = id(), innings = id();
        List<Map<String, Object>> balls = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            balls.add(Map.of("expectedVersion", 0, "eventId", id(), "inningsId", innings, "strikerId", p1,
                    "nonStrikerId", p2, "bowlerId", p3, "batterRuns", 2, "extraType", "NONE"));
        }
        Map<String, Object> data = Map.of(
                "players", List.of(player(p1, "Ann"), player(p2, "Bea"), player(p3, "Cat"), player(p4, "Dee")),
                "teams", List.of(team(t1, "North", p1, p2), team(t2, "South", p3, p4)),
                "tournaments", List.of(),
                "matches", List.of(Map.of("id", match, "finalStatus", "ABANDONED",
                        "data", Map.of("teamAId", t1, "teamBId", t2, "matchFormat", "CUSTOM", "oversPerInnings", 1,
                                "playersPerTeam", 2, "tossWinnerId", t1, "tossDecision", "BAT",
                                "teamASquad", Game.squad(List.of(p1, p2)), "teamBSquad", Game.squad(List.of(p3, p4))),
                        "innings", List.of(Map.of("strikerId", p1, "nonStrikerId", p2, "bowlerId", p3, "balls", balls)))));
        JsonNode first = owner.call("POST", "/api/v1/import", data).ok();
        assertEquals(7, first.size());
        first.forEach(r -> assertEquals("CREATED", r.get("outcome").asText(), r.toString()));
        JsonNode view = owner.get("/api/v1/matches/" + first.at("/6/serverId").asText()).ok();
        assertEquals(12, view.at("/innings/0/totalRuns").asInt());
        assertEquals("ABANDONED", view.at("/match/status").asText());

        owner.call("POST", "/api/v1/import", data).ok().forEach(r -> assertEquals("EXISTING", r.get("outcome").asText()));
        assertEquals(1, owner.get("/api/v1/matches").ok().size());
    }

    @Test
    void importsAGuestQuickMatch() {
        String t1 = id(), t2 = id(), match = id(), innings = id();
        List<String> north = List.of(id(), id()), south = List.of(id(), id());
        List<Map<String, Object>> balls = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            balls.add(Map.of("expectedVersion", 0, "eventId", id(), "inningsId", innings, "strikerId", north.get(0),
                    "nonStrikerId", north.get(1), "bowlerId", south.get(0), "batterRuns", 3, "extraType", "NONE"));
        }
        Map<String, Object> data = Map.of(
                "players", List.of(),
                "teams", List.of(team(t1, "Quick North " + t1.substring(0, 6)), team(t2, "Quick South " + t2.substring(0, 6))),
                "tournaments", List.of(),
                "matches", List.of(Map.of("id", match, "teamAStandIns", north, "teamBStandIns", south,
                        "data", Map.of("teamAId", t1, "teamBId", t2, "matchFormat", "CUSTOM", "oversPerInnings", 1,
                                "playersPerTeam", 2, "tossWinnerId", t1, "tossDecision", "BAT", "quick", true,
                                "teamASquad", List.of(), "teamBSquad", List.of()),
                        "innings", List.of(Map.of("strikerId", north.get(0), "nonStrikerId", north.get(1),
                                "bowlerId", south.get(0), "balls", balls)))));
        JsonNode first = owner.call("POST", "/api/v1/import", data).ok();
        first.forEach(r -> assertEquals("CREATED", r.get("outcome").asText(), r.toString()));
        JsonNode view = owner.get("/api/v1/matches/" + first.at("/2/serverId").asText()).ok();
        assertTrue(view.at("/match/quick").asBoolean());
        assertEquals(18, view.at("/innings/0/totalRuns").asInt());
        assertEquals("Player 1", view.at("/teams/0/players/0/name").asText());

        owner.call("POST", "/api/v1/import", data).ok().forEach(r -> assertEquals("EXISTING", r.get("outcome").asText()));
    }

    private static String id() {
        return UUID.randomUUID().toString();
    }

    private static Map<String, Object> player(String id, String name) {
        return Map.of("id", id, "data", Map.of("fullName", name));
    }

    private static Map<String, Object> team(String id, String name, String... players) {
        return Map.of("id", id, "data", Map.of("name", name), "players",
                Arrays.stream(players).map(p -> Map.of("playerId", p)).toList());
    }
}
