package com.eternivity.cricketscorer.scoring;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Runs the rule tests shared with the frontend engine (identical copy in its src/engine/fixtures/).
 *
 * Teams are A1..An and B1..Bn, and A bats first. Each ball lists only what differs from a dot ball.
 * Gaps are filled here: vacant ends take the next unused batter, and a new over is bowled by number
 * (over % players). A ball with "error" must be refused with a message containing that text.
 */
class ScoringFixturesTest {

    @TestFactory
    Stream<DynamicTest> sharedFixtures() throws IOException {
        JsonNode all = new ObjectMapper().readTree(getClass().getResource("/scoring-fixtures/fixtures.json"));
        return StreamSupport.stream(all.spliterator(), false)
                .map(f -> DynamicTest.dynamicTest(f.get("name").asText(), () -> run(f)));
    }

    private void run(JsonNode fixture) {
        int players = fixture.path("players").asInt(11);
        JsonNode r = fixture.path("rules");
        boolean lastManStands = r.path("lastManStands").asBoolean(false);
        Rules rules = new Rules(r.path("overs").asInt(20), 6, players - (lastManStands ? 0 : 1),
                r.has("maxOversPerBowler") ? r.get("maxOversPerBowler").asInt() : null,
                r.path("freeHit").asBoolean(true), 1, 1, lastManStands);
        boolean superOver = fixture.path("superOver").asBoolean(false);
        List<MatchEngine.InningsSummary> done = new ArrayList<>();

        for (JsonNode spec : fixture.get("innings")) {
            MatchEngine.Outcome due = MatchEngine.evaluate("A", done, superOver);
            String bat = due.nextBattingTeamId();
            assertNotNull(bat, "another innings should be due");
            if (spec.has("batting")) assertEquals(spec.get("batting").asText(), bat, "batting side");
            String bowl = bat.equals("A") ? "B" : "A";
            Rules conditions = due.nextIsSuperOver() ? rules.forSuperOver() : rules;
            InningsEngine engine = new InningsEngine(conditions, side(bat, players),
                    side(bowl, players), side(bowl, players), due.nextTarget());
            for (JsonNode b : spec.get("balls")) play(engine, b, bat, bowl, players);
            check(engine, spec.get("expect"));
            done.add(new MatchEngine.InningsSummary(bat, bowl, engine.runs(), engine.wickets(),
                    conditions.maxWickets(), engine.isComplete()));
        }
        if (fixture.has("result")) {
            JsonNode want = fixture.get("result");
            MatchEngine.Outcome got = MatchEngine.evaluate("A", done, superOver);
            assertEquals(want.get("type").asText(), got.resultType());
            assertEquals(text(want, "winner"), got.winnerTeamId());
            assertEquals(want.get("margin").asInt(), got.margin());
        }
    }

    private void play(InningsEngine engine, JsonNode b, String bat, String bowl, int players) {
        Iterator<String> fresh = side(bat, players).stream().filter(id -> !engine.batting().containsKey(id)).iterator();
        String striker = engine.strikerId() != null ? engine.strikerId() : fresh.hasNext() ? fresh.next() : null;
        String nonStriker = engine.nonStrikerId() != null ? engine.nonStrikerId() : fresh.hasNext() ? fresh.next() : null;
        if (b.has("s")) striker = b.get("s").asText();
        if (b.has("ns")) nonStriker = b.get("ns").asText();
        String bowler = b.has("b") ? b.get("b").asText() : engine.bowlerId() != null ? engine.bowlerId()
                : bowl + (engine.legalBalls() / 6 % players + 1);
        String how = text(b, "w");
        String out = b.has("out") ? b.get("out").asText() : how == null ? null : striker;
        Ball ball = new Ball(striker, nonStriker, bowler, b.path("r").asInt(), b.path("boundary").asBoolean(),
                b.path("x").asText("NONE"), b.path("xr").asInt(), text(b, "x2"), b.path("p").asInt(), how, out, text(b, "f"));
        if (b.has("error")) {
            RuleViolationException ex = assertThrows(RuleViolationException.class, () -> engine.apply(ball), b.toString());
            assertTrue(ex.getMessage().contains(b.get("error").asText()), ex.getMessage() + " <- " + b);
        } else {
            engine.apply(ball);
        }
    }

    private void check(InningsEngine e, JsonNode want) {
        want.fields().forEachRemaining(entry -> {
            JsonNode v = entry.getValue();
            switch (entry.getKey()) {
                case "runs" -> assertEquals(v.asInt(), e.runs(), "runs");
                case "wickets" -> assertEquals(v.asInt(), e.wickets(), "wickets");
                case "legalBalls" -> assertEquals(v.asInt(), e.legalBalls(), "legalBalls");
                case "complete" -> assertEquals(v.asBoolean(), e.isComplete(), "complete");
                case "freeHitNext" -> assertEquals(v.asBoolean(), e.freeHitNext(), "freeHitNext");
                case "striker" -> assertEquals(v.isNull() ? null : v.asText(), e.strikerId(), "striker");
                case "nonStriker" -> assertEquals(v.isNull() ? null : v.asText(), e.nonStrikerId(), "nonStriker");
                case "bowler" -> assertEquals(v.isNull() ? null : v.asText(), e.bowlerId(), "bowler");
                case "batting" -> cards(v, e.batting());
                case "bowling" -> cards(v, e.bowling());
                default -> fail("Unknown expectation " + entry.getKey());
            }
        });
    }

    private void cards(JsonNode want, Map<String, ?> got) {
        want.fields().forEachRemaining(player -> player.getValue().fields().forEachRemaining(f -> {
            try {
                Object card = got.get(player.getKey());
                Object value = card.getClass().getField(f.getKey()).get(card);
                assertEquals(f.getValue().asText(), String.valueOf(value), player.getKey() + "." + f.getKey());
            } catch (ReflectiveOperationException ex) {
                fail(ex);
            }
        }));
    }

    private static List<String> side(String team, int players) {
        return IntStream.rangeClosed(1, players).mapToObj(i -> team + i).toList();
    }

    private static String text(JsonNode node, String field) {
        return node.hasNonNull(field) ? node.get(field).asText() : null;
    }
}
