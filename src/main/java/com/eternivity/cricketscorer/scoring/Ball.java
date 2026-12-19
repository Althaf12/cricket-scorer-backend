package com.eternivity.cricketscorer.scoring;

/**
 * One scoring event as entered by the scorer. See "Scoring conventions" in the workspace CLAUDE.md.
 * extraRuns includes the wide or no-ball run itself.
 */
public record Ball(String strikerId, String nonStrikerId, String bowlerId,
                   int batterRuns, boolean boundary,
                   String extraType, int extraRuns, String secondaryExtraType, int penaltyRuns,
                   String dismissalType, String dismissedPlayerId, String fielderId) {

    public int totalRuns() {
        return batterRuns + extraRuns + penaltyRuns;
    }

    public boolean is(String type) {
        return type.equals(extraType);
    }
}
