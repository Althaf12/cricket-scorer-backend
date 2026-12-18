package com.eternivity.cricketscorer.util;

import java.util.Set;

/**
 * Application-wide constants for the Cricket Scorer backend.
 */
public final class Constants {

    private Constants() {}

    // Allowed page sizes exposed to API and enforced in services
    public static final Set<Integer> ALLOWED_PAGE_SIZES = Set.of(10, 20, 50, 100);

    // Valid match formats
    public static final Set<String> VALID_MATCH_FORMATS = Set.of(
            "T5", "T10", "T20", "ODI", "TEST", "CUSTOM");

    // Valid match statuses
    public static final Set<String> VALID_MATCH_STATUSES = Set.of(
            "PLANNED", "ONGOING", "PAUSED", "COMPLETED", "ABANDONED", "NO_RESULT");

    // Valid innings statuses
    public static final Set<String> VALID_INNINGS_STATUSES = Set.of(
            "NOT_STARTED", "ONGOING", "COMPLETED", "DECLARED", "ABANDONED");

    // Valid extra types
    public static final Set<String> VALID_EXTRA_TYPES = Set.of(
            "NONE", "WIDE", "NO_BALL", "BYE", "LEG_BYE", "PENALTY");

    // Valid dismissal types
    public static final Set<String> VALID_DISMISSAL_TYPES = Set.of(
            "BOWLED", "CAUGHT", "CAUGHT_AND_BOWLED", "LBW", "RUN_OUT",
            "STUMPED", "HIT_WICKET", "HIT_THE_BALL_TWICE",
            "OBSTRUCTING_THE_FIELD", "TIMED_OUT", "RETIRED_OUT", "RETIRED_HURT");

    // Valid tournament formats
    public static final Set<String> VALID_TOURNAMENT_FORMATS = Set.of(
            "LEAGUE", "KNOCKOUT", "GROUP_KNOCKOUT", "CUSTOM");

    // Valid tournament statuses
    public static final Set<String> VALID_TOURNAMENT_STATUSES = Set.of(
            "PLANNED", "ONGOING", "COMPLETED", "CANCELLED");

    // Valid batting styles
    public static final Set<String> VALID_BATTING_STYLES = Set.of("RIGHT_HAND", "LEFT_HAND");

    // Valid primary roles
    public static final Set<String> VALID_PRIMARY_ROLES = Set.of(
            "BATTER", "BOWLER", "ALL_ROUNDER", "WICKETKEEPER");

    // Valid ball types
    public static final Set<String> VALID_BALL_TYPES = Set.of(
            "LEATHER", "TENNIS", "SOFT", "OTHER");

    // Maximum deliveries per over (balls per over)
    public static final int BALLS_PER_OVER = 6;

    // Maximum runs on a single delivery (6 is the highest boundary; extras may add more)
    public static final int MAX_RUNS_PER_DELIVERY = 6;

    // Maximum overs per bowler default (configurable per match)
    public static final int DEFAULT_MAX_OVERS_PER_BOWLER = 10;

    // Public token / scorer credential length in bytes (32 bytes -> 64 hex chars)
    public static final int TOKEN_BYTES = 32;
}