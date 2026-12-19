package com.eternivity.cricketscorer.scoring;

/**
 * Playing conditions for one innings. maxOversPerBowler is null when there is no limit. With
 * lastManStands the last batter carries on alone, so maxWickets is the whole side.
 */
public record Rules(int overs, int ballsPerOver, int maxWickets, Integer maxOversPerBowler,
                    boolean freeHit, int wideRuns, int noBallRuns, boolean lastManStands) {

    /** One over, two wickets, any bowler. */
    public Rules forSuperOver() {
        return new Rules(1, ballsPerOver, Math.min(2, maxWickets), null, freeHit, wideRuns, noBallRuns, lastManStands);
    }

    public int maxBalls() {
        return overs * ballsPerOver;
    }
}
