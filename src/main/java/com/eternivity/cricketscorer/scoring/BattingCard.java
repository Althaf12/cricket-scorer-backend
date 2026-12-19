package com.eternivity.cricketscorer.scoring;

/** Running figures for one batter in one innings. */
public class BattingCard {
    public final String playerId;
    public int runs;
    public int balls;
    public int fours;
    public int sixes;
    public boolean out;
    /** Set for dismissals and for RETIRED_HURT; cleared if a retired batter returns. */
    public String dismissalType;
    public String bowlerId;
    public String fielderId;

    BattingCard(String playerId) {
        this.playerId = playerId;
    }
}
