package com.eternivity.cricketscorer.util;

import com.eternivity.cricketscorer.exception.BadRequestException;

import java.util.Set;

/** Allowed values for coded fields. The frontend lists the same codes in src/types/. */
public final class Constants {

    private Constants() {}

    public static final Set<String> VALID_MATCH_FORMATS = Set.of("T5", "T10", "T20", "ODI", "CUSTOM");
    public static final Set<String> VALID_STAGES =
            Set.of("LEAGUE", "GROUP", "QUARTER_FINAL", "SEMI_FINAL", "FINAL", "OTHER");
    /** Stages that count towards the points table. */
    public static final Set<String> TABLE_STAGES = Set.of("LEAGUE", "GROUP");
    public static final Set<String> VALID_TOSS_DECISIONS = Set.of("BAT", "BOWL");
    public static final Set<String> VALID_BALL_TYPES = Set.of("LEATHER", "TENNIS", "SOFT", "OTHER");
    public static final Set<String> VALID_TOURNAMENT_FORMATS = Set.of("LEAGUE", "KNOCKOUT", "GROUP_KNOCKOUT", "CUSTOM");
    public static final Set<String> VALID_TOURNAMENT_STATUSES = Set.of("PLANNED", "ONGOING", "COMPLETED", "CANCELLED");
    public static final Set<String> VALID_BATTING_STYLES = Set.of("RIGHT_HAND", "LEFT_HAND");
    public static final Set<String> VALID_BOWLING_STYLES = Set.of(
            "RIGHT_FAST", "RIGHT_MEDIUM", "RIGHT_OFF_SPIN", "RIGHT_LEG_SPIN",
            "LEFT_FAST", "LEFT_MEDIUM", "LEFT_ORTHODOX", "LEFT_WRIST_SPIN", "NONE");
    public static final Set<String> VALID_PRIMARY_ROLES = Set.of("BATTER", "BOWLER", "ALL_ROUNDER", "WICKETKEEPER");

    /** Null is allowed; required fields are checked separately. */
    public static void check(String value, Set<String> allowed, String field) {
        if (value != null && !allowed.contains(value)) throw new BadRequestException("Unknown " + field + ": " + value);
    }
}
