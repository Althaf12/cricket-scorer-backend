package com.eternivity.cricketscorer.scoring;

import java.util.HashSet;
import java.util.Set;

/** Running figures for one bowler in one innings. */
public class BowlingCard {
    public final String playerId;
    public int legalBalls;
    public int runs;
    public int wickets;
    public int maidens;
    public int wides;
    public int noBalls;
    public int dots;
    final Set<Integer> oversTouched = new HashSet<>();

    BowlingCard(String playerId) {
        this.playerId = playerId;
    }

    /** Overs bowled in full or in part. */
    public int oversBegun() {
        return oversTouched.size();
    }
}
