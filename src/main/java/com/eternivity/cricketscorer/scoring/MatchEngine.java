package com.eternivity.cricketscorer.scoring;

import java.util.List;

/** Works out the result, or which side bats next. Mirrors src/engine/match.ts in the frontend. */
public final class MatchEngine {

    private MatchEngine() {}

    public record InningsSummary(String battingTeamId, String bowlingTeamId, int runs, int wickets,
                                 int maxWickets, boolean complete) {}

    /**
     * Exactly one of these applies: an innings is in progress (both null), another innings is
     * due (nextBattingTeamId set), or the match is over (resultType set).
     */
    public record Outcome(String nextBattingTeamId, Integer nextTarget, boolean nextIsSuperOver,
                          String resultType, String winnerTeamId, int margin) {

        static final Outcome IN_PROGRESS = new Outcome(null, null, false, null, null, 0);

        static Outcome next(String team, Integer target, boolean superOver) {
            return new Outcome(team, target, superOver, null, null, 0);
        }

        static Outcome result(String type, String winner, int margin) {
            return new Outcome(null, null, false, type, winner, margin);
        }
    }

    public static Outcome evaluate(String firstBattingTeamId, List<InningsSummary> innings, boolean superOverEnabled) {
        if (innings.isEmpty()) return Outcome.next(firstBattingTeamId, null, false);
        InningsSummary last = innings.get(innings.size() - 1);
        if (!last.complete()) return Outcome.IN_PROGRESS;
        boolean superOver = innings.size() > 2;
        if (innings.size() % 2 == 1) {
            return Outcome.next(last.bowlingTeamId(), last.runs() + 1, superOver);
        }
        InningsSummary first = innings.get(innings.size() - 2);
        if (last.runs() == first.runs()) {
            // The side that batted second goes first in the next super over.
            return superOverEnabled ? Outcome.next(last.battingTeamId(), null, true) : Outcome.result("TIE", null, 0);
        }
        boolean chased = last.runs() > first.runs();
        String winner = chased ? last.battingTeamId() : first.battingTeamId();
        if (superOver) return Outcome.result("SUPER_OVER", winner, 0);
        return chased ? Outcome.result("WICKETS", winner, last.maxWickets() - last.wickets())
                : Outcome.result("RUNS", winner, first.runs() - last.runs());
    }

    public static String describe(String resultType, String winnerName, int margin) {
        return switch (resultType) {
            case "RUNS" -> winnerName + " won by " + margin + (margin == 1 ? " run" : " runs");
            case "WICKETS" -> winnerName + " won by " + margin + (margin == 1 ? " wicket" : " wickets");
            case "SUPER_OVER" -> winnerName + " won the super over";
            case "TIE" -> "Match tied";
            case "NO_RESULT" -> "No result";
            case "ABANDONED" -> "Match abandoned";
            default -> throw new IllegalArgumentException("Unknown result type " + resultType);
        };
    }
}
