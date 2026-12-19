package com.eternivity.cricketscorer.dto;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Career figures. Averages and rates are null when they are undefined. Super overs are excluded. */
public record PlayerStats(int matches, Batting batting, Bowling bowling, Fielding fielding, List<Appearance> recent) {

    public record Batting(int innings, int notOuts, int runs, int balls, int fours, int sixes, int fifties, int hundreds,
                          int highScore, boolean highScoreNotOut, Double average, Double strikeRate) {}

    public record Bowling(int innings, int legalBalls, int runs, int wickets, int maidens, int bestWickets, int bestRuns,
                          Double average, Double economy, Double strikeRate) {}

    public record Fielding(int catches, int stumpings, int runOuts) {}

    /** One match, newest first. runs and wickets are null if the player did not bat or bowl. */
    public record Appearance(UUID matchId, LocalDate matchDate, String opponent,
                             Integer runs, Integer balls, boolean out, Integer wickets, Integer runsConceded) {}
}
