package com.eternivity.cricketscorer.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Creates or replaces a match that has not started. Squads and toss may be left out until then. */
public record MatchRequest(
        @Size(max = 150) String title,
        @NotNull UUID teamAId,
        @NotNull UUID teamBId,
        UUID tournamentId,
        @Size(max = 30) String stage,
        @Min(1) @Max(999) Integer matchNumber,
        @NotNull String matchFormat,
        @NotNull @Min(1) @Max(50) Integer oversPerInnings,
        @NotNull @Min(2) @Max(11) Integer playersPerTeam,
        @Min(1) @Max(50) Integer maxOversPerBowler,
        @Min(4) @Max(8) Integer ballsPerOver,
        Boolean freeHitEnabled,
        Boolean superOverEnabled,
        Boolean lastManStands,
        @Min(1) @Max(5) Integer wideRuns,
        @Min(1) @Max(5) Integer noBallRuns,
        String ballType,
        @Size(max = 200) String venue,
        LocalDate matchDate,
        UUID tossWinnerId,
        String tossDecision,
        @Valid @Size(max = 20) List<SquadEntry> teamASquad,
        @Valid @Size(max = 20) List<SquadEntry> teamBSquad,
        /** A quick match: no squads, no tournament. Null means a full match. */
        Boolean quick) {

    /** In batting order. */
    public record SquadEntry(@NotNull UUID playerId, boolean captain, boolean keeper, boolean substitute) {}
}
