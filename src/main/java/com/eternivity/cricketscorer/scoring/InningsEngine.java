package com.eternivity.cricketscorer.scoring;

import java.util.*;

/**
 * Replays an innings ball by ball, enforcing the laws.
 * Mirrors src/engine/innings.ts in the frontend; both must pass the shared scoring fixtures.
 */
public class InningsEngine {

    private static final Set<String> NOT_A_BALL = Set.of("RETIRED_HURT", "RETIRED_OUT", "TIMED_OUT");
    private static final Set<String> BOWLER_WICKETS =
            Set.of("BOWLED", "CAUGHT", "CAUGHT_AND_BOWLED", "LBW", "STUMPED", "HIT_WICKET");
    private static final Set<String> ANYTIME = Set.of("RUN_OUT", "OBSTRUCTING_THE_FIELD", "HIT_THE_BALL_TWICE");
    private static final Set<String> ON_WIDE = Set.of("RUN_OUT", "OBSTRUCTING_THE_FIELD", "STUMPED", "HIT_WICKET");
    private static final Set<String> ON_FREE_HIT_WIDE = Set.of("RUN_OUT", "OBSTRUCTING_THE_FIELD");
    private static final Set<String> EITHER_BATTER = Set.of("RUN_OUT", "OBSTRUCTING_THE_FIELD",
            "RETIRED_HURT", "RETIRED_OUT", "TIMED_OUT");
    private static final Set<String> BYES = Set.of("BYE", "LEG_BYE");
    private static final Set<String> EXTRA_TYPES = Set.of("NONE", "WIDE", "NO_BALL", "BYE", "LEG_BYE", "PENALTY");
    private static final Set<String> DISMISSALS = Set.of("BOWLED", "CAUGHT", "CAUGHT_AND_BOWLED", "LBW", "STUMPED",
            "HIT_WICKET", "RUN_OUT", "OBSTRUCTING_THE_FIELD", "HIT_THE_BALL_TWICE",
            "RETIRED_HURT", "RETIRED_OUT", "TIMED_OUT");
    private static final int MAX_BATTER_RUNS = 8;
    private static final int MAX_EXTRA_RUNS = 20;

    /** Facts about an event that the engine works out rather than trusting the client. */
    public record Applied(int overNumber, boolean countsAsBall, boolean freeHit, boolean wicket) {}

    public record FallOfWicket(int wicket, int runs, int legalBalls, String playerId) {}

    private final Rules rules;
    private final Set<String> battingIds;
    private final Set<String> bowlingIds;
    private final Set<String> fieldingIds;
    private final Integer target;

    private int runs;
    private int wickets;
    private int legalBalls;
    private int oversBegun;
    private String strikerId;
    private String nonStrikerId;
    private String bowlerId;
    private String lastOverBowlerId;
    private boolean freeHitNext;
    private int overBowlerRuns;
    private final Set<String> overBowlers = new HashSet<>();
    private final Set<String> dismissed = new HashSet<>();
    private final Map<String, BattingCard> batting = new LinkedHashMap<>();
    private final Map<String, BowlingCard> bowling = new LinkedHashMap<>();
    private final List<FallOfWicket> fallOfWickets = new ArrayList<>();
    private final List<Applied> applied = new ArrayList<>();

    /** fieldingIds also contains substitutes, who may field but not bowl. */
    public InningsEngine(Rules rules, Collection<String> battingIds, Collection<String> bowlingIds,
                         Collection<String> fieldingIds, Integer target) {
        this.rules = rules;
        this.battingIds = Set.copyOf(battingIds);
        this.bowlingIds = Set.copyOf(bowlingIds);
        this.fieldingIds = Set.copyOf(fieldingIds);
        this.target = target;
    }

    public InningsEngine replay(List<Ball> balls) {
        balls.forEach(this::apply);
        return this;
    }

    /** Validates before changing anything, so a rejected ball leaves the innings untouched. */
    public Applied apply(Ball ball) {
        boolean event = ball.dismissalType() != null && NOT_A_BALL.contains(ball.dismissalType());
        // A batter may have gone off after the over that a shortened innings now ends with.
        require(!isComplete() || (event && !isWonOrAllOut()), "This innings is already complete");
        boolean delivered = !event && !ball.is("PENALTY");
        boolean legal = delivered && !ball.is("WIDE") && !ball.is("NO_BALL");
        boolean freeHit = delivered && freeHitNext;

        checkPair(ball.strikerId(), ball.nonStrikerId());
        if (delivered) checkBowler(ball.bowlerId());
        checkRuns(ball, event);
        checkDismissal(ball, event, freeHit);

        int over = legalBalls / rules.ballsPerOver();
        strikerId = ball.strikerId();
        nonStrikerId = ball.nonStrikerId();
        BattingCard striker = enter(strikerId);
        boolean alone = nonStrikerId == null;
        if (!alone) enter(nonStrikerId);

        if (!event) oversBegun = over + 1;
        runs += ball.totalRuns();
        striker.runs += ball.batterRuns();
        if (ball.boundary()) {
            if (ball.batterRuns() == 4) striker.fours++;
            else striker.sixes++;
        }
        if (delivered) {
            if (!ball.is("WIDE")) striker.balls++;
            applyToBowler(ball, legal, over);
            if (legal) legalBalls++;
            if (rules.freeHit()) {
                if (ball.is("NO_BALL")) freeHitNext = true;
                else if (legal) freeHitNext = false;
            }
            if (!alone && runsRan(ball) % 2 != 0) swapEnds();
        }

        boolean wicket = applyDismissal(ball);

        if (legal && legalBalls % rules.ballsPerOver() == 0) {
            if (overBowlers.size() == 1 && overBowlerRuns == 0) bowling.get(bowlerId).maidens++;
            lastOverBowlerId = bowlerId;
            bowlerId = null;
            overBowlers.clear();
            overBowlerRuns = 0;
            if (!alone) swapEnds();
        }
        // The last batter always takes strike.
        if (strikerId == null && nonStrikerId != null && mayBatAlone(nonStrikerId)) swapEnds();
        Applied result = new Applied(over, legal, freeHit, wicket);
        applied.add(result);
        return result;
    }

    /** Whether everyone else is out or has retired hurt, and the match lets the last batter carry on. */
    public boolean mayBatAlone(String batter) {
        return rules.lastManStands() && battingIds.stream().allMatch(id -> id.equals(batter) || dismissed.contains(id)
                || (batting.containsKey(id) && "RETIRED_HURT".equals(batting.get(id).dismissalType)));
    }

    /**
     * Both must be available to bat, and anyone already in and not out must still be there.
     * nonStriker is null when the last batter is on their own.
     */
    public void checkPair(String striker, String nonStriker) {
        require(striker != null && (nonStriker != null || rules.lastManStands()), "Choose both batters");
        require(nonStriker != null || mayBatAlone(striker), "Only the last batter can bat alone");
        require(!striker.equals(nonStriker), "The two batters must be different players");
        for (String id : nonStriker == null ? List.of(striker) : List.of(striker, nonStriker)) {
            require(battingIds.contains(id), "That batter is not in the batting side");
            require(!dismissed.contains(id), "That batter is already out");
        }
        for (String survivor : Arrays.asList(strikerId, nonStrikerId)) {
            require(survivor == null || survivor.equals(striker) || survivor.equals(nonStriker),
                    "A batter who is not out cannot be replaced");
        }
    }

    public void checkBowler(String bowler) {
        require(bowler != null, "Choose a bowler");
        require(bowlingIds.contains(bowler), "That bowler is not in the bowling side");
        require(!bowler.equals(lastOverBowlerId), "A bowler cannot bowl two overs in a row");
        BowlingCard card = bowling.get(bowler);
        if (card == null || rules.maxOversPerBowler() == null) return;
        int over = legalBalls / rules.ballsPerOver();
        require(card.oversTouched.contains(over) || card.oversTouched.size() < rules.maxOversPerBowler(),
                "That bowler has no overs left");
    }

    private void checkRuns(Ball ball, boolean event) {
        String type = ball.extraType();
        require(type != null && EXTRA_TYPES.contains(type), "Unknown type of extra");
        require(ball.batterRuns() >= 0 && ball.batterRuns() <= MAX_BATTER_RUNS, "Bat runs are out of range");
        require(ball.extraRuns() >= 0 && ball.extraRuns() <= MAX_EXTRA_RUNS, "Extra runs are out of range");
        require(ball.penaltyRuns() >= 0 && ball.penaltyRuns() <= MAX_EXTRA_RUNS, "Penalty runs are out of range");
        require(!ball.boundary() || ball.batterRuns() == 4 || ball.batterRuns() == 6,
                "A boundary must be worth 4 or 6");
        require(ball.secondaryExtraType() == null || ball.is("NO_BALL"),
                "Only a no-ball can also have byes or leg byes");
        if (event) {
            require("NONE".equals(type) && ball.totalRuns() == 0, "No runs can be scored on this event");
            return;
        }
        switch (type) {
            case "NONE" -> require(ball.extraRuns() == 0, "Extra runs need a type of extra");
            case "WIDE" -> require(ball.batterRuns() == 0 && ball.extraRuns() >= rules.wideRuns(),
                    "A wide scores extras only");
            case "NO_BALL" -> {
                if (ball.secondaryExtraType() == null) {
                    require(ball.extraRuns() == rules.noBallRuns(), "Runs beyond the no-ball must be bat runs or byes");
                } else {
                    require(BYES.contains(ball.secondaryExtraType())
                                    && ball.batterRuns() == 0 && ball.extraRuns() > rules.noBallRuns(),
                            "Byes on a no-ball cannot be combined with bat runs");
                }
            }
            case "PENALTY" -> require(ball.batterRuns() == 0 && ball.extraRuns() == 0 && ball.penaltyRuns() > 0,
                    "A penalty needs penalty runs only");
            default -> require(ball.batterRuns() == 0 && ball.extraRuns() >= 1, "Byes need at least one run");
        }
    }

    private void checkDismissal(Ball ball, boolean event, boolean freeHit) {
        String how = ball.dismissalType();
        if (how == null) {
            require(ball.dismissedPlayerId() == null, "Choose how the batter was out");
            return;
        }
        require(DISMISSALS.contains(how), "Unknown type of dismissal");
        String who = ball.dismissedPlayerId();
        require(who != null && (who.equals(ball.strikerId()) || who.equals(ball.nonStrikerId())),
                "The player out must be one of the two batters");
        require(EITHER_BATTER.contains(how) || who.equals(ball.strikerId()), "Only the striker can be out that way");
        require(ball.fielderId() == null || fieldingIds.contains(ball.fielderId()),
                "That fielder is not in the bowling side");
        if (event) return;
        boolean allowed = switch (ball.extraType()) {
            case "NONE" -> !freeHit || ANYTIME.contains(how);
            case "WIDE" -> (freeHit ? ON_FREE_HIT_WIDE : ON_WIDE).contains(how);
            case "NO_BALL", "BYE", "LEG_BYE" -> ANYTIME.contains(how);
            default -> false;
        };
        require(allowed, freeHit ? "That dismissal is not possible on a free hit"
                : "That dismissal is not possible on this delivery");
        require(!BOWLER_WICKETS.contains(how) || ball.batterRuns() == 0, "No bat runs can be scored on that dismissal");
    }

    private void applyToBowler(Ball ball, boolean legal, int over) {
        bowlerId = ball.bowlerId();
        BowlingCard card = bowling.computeIfAbsent(bowlerId, BowlingCard::new);
        card.oversTouched.add(over);
        overBowlers.add(bowlerId);
        int charged = ball.batterRuns();
        if (ball.is("WIDE")) {
            charged += ball.extraRuns();
            card.wides++;
        } else if (ball.is("NO_BALL")) {
            charged += rules.noBallRuns();
            card.noBalls++;
        }
        card.runs += charged;
        overBowlerRuns += charged;
        if (legal) {
            card.legalBalls++;
            if (charged == 0) card.dots++;
        }
        if (ball.dismissalType() != null && BOWLER_WICKETS.contains(ball.dismissalType())) card.wickets++;
    }

    /** Vacates the dismissed batter's end. Returns whether a wicket fell. */
    private boolean applyDismissal(Ball ball) {
        String how = ball.dismissalType();
        if (how == null) return false;
        String who = ball.dismissedPlayerId();
        BattingCard card = batting.get(who);
        card.dismissalType = how;
        card.bowlerId = BOWLER_WICKETS.contains(how) ? ball.bowlerId() : null;
        card.fielderId = ball.fielderId();
        if (who.equals(strikerId)) strikerId = null;
        else nonStrikerId = null;
        if ("RETIRED_HURT".equals(how)) return false;
        card.out = true;
        dismissed.add(who);
        wickets++;
        fallOfWickets.add(new FallOfWicket(wickets, runs, legalBalls, who));
        return true;
    }

    /** Runs the batters physically ran, which decide who is on strike. */
    private int runsRan(Ball ball) {
        int bat = ball.boundary() ? 0 : ball.batterRuns();
        return switch (ball.extraType()) {
            case "WIDE" -> ball.extraRuns() - rules.wideRuns();
            case "NO_BALL" -> bat + ball.extraRuns() - rules.noBallRuns();
            case "BYE", "LEG_BYE" -> ball.extraRuns();
            default -> bat;
        };
    }

    private BattingCard enter(String id) {
        BattingCard card = batting.computeIfAbsent(id, BattingCard::new);
        if ("RETIRED_HURT".equals(card.dismissalType)) {
            card.dismissalType = null;
            card.fielderId = null;
        }
        return card;
    }

    private void swapEnds() {
        String held = strikerId;
        strikerId = nonStrikerId;
        nonStrikerId = held;
    }

    private static void require(boolean ok, String message) {
        if (!ok) throw new RuleViolationException(message);
    }

    public boolean isComplete() {
        return !applied.isEmpty() && (isWonOrAllOut() || legalBalls >= rules.maxBalls());
    }

    private boolean isWonOrAllOut() {
        return (target != null && runs >= target) || wickets >= rules.maxWickets();
    }

    public int runs() { return runs; }
    public int wickets() { return wickets; }
    public int legalBalls() { return legalBalls; }
    /** Including one with only a wide so far. The innings cannot be cut to fewer. */
    public int oversBegun() { return oversBegun; }
    /** Null when a new batter must come to this end, or nobody is left to. */
    public String strikerId() { return strikerId; }
    public String nonStrikerId() { return nonStrikerId; }
    /** Null at the start of an over. */
    public String bowlerId() { return bowlerId; }
    public boolean freeHitNext() { return freeHitNext; }
    public Set<String> dismissed() { return Collections.unmodifiableSet(dismissed); }
    public Map<String, BattingCard> batting() { return Collections.unmodifiableMap(batting); }
    public Map<String, BowlingCard> bowling() { return Collections.unmodifiableMap(bowling); }
    public List<FallOfWicket> fallOfWickets() { return Collections.unmodifiableList(fallOfWickets); }
    public List<Applied> applied() { return Collections.unmodifiableList(applied); }
}
