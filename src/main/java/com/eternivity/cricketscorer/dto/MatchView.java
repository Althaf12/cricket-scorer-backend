package com.eternivity.cricketscorer.dto;

import com.fasterxml.jackson.annotation.JsonFormat;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Everything a screen needs to show a match. Used by the scorer, scorecard, match lists and the
 * public live page, so it must never contain owner details. Lists omit squads and deliveries.
 * The frontend type of the same name is src/types/match.ts.
 */
public record MatchView(MatchInfo match, List<TeamView> teams, List<InningsView> innings) {

    public record MatchInfo(
            UUID id, String title, UUID tournamentId, String stage, Integer matchNumber,
            String matchFormat, int oversPerInnings, int playersPerTeam, Integer maxOversPerBowler, int ballsPerOver,
            boolean freeHitEnabled, boolean superOverEnabled, boolean lastManStands, boolean quick, int wideRuns, int noBallRuns,
            String ballType, String venue, LocalDate matchDate, UUID tossWinnerId, String tossDecision,
            String status, String resultType, UUID winnerTeamId, String matchResult, long version,
            @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss") LocalDateTime createdAt,
            @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss") LocalDateTime updatedAt) {}

    /** Team A is always first. */
    public record TeamView(UUID id, String name, String shortName, String logoUrl, List<SquadPlayer> players) {}

    public record SquadPlayer(UUID playerId, String name, int battingOrder,
                              boolean captain, boolean keeper, boolean substitute) {}

    public record InningsView(
            UUID id, int inningsNumber, UUID battingTeamId, UUID bowlingTeamId, String status, boolean superOver,
            boolean lastManStands, Integer target, int totalRuns, int wicketsLost, int legalBalls,
            UUID strikerId, UUID nonStrikerId, UUID bowlerId, List<DeliveryView> deliveries) {}

    public record DeliveryView(
            UUID eventId, int sequenceNumber, int overNumber, UUID strikerId, UUID nonStrikerId, UUID bowlerId,
            int batterRuns, boolean boundary, String extraType, int extraRuns, String secondaryExtraType, int penaltyRuns,
            boolean freeHit, boolean countsAsBall, boolean wicket,
            String dismissalType, UUID dismissedPlayerId, UUID fielderId, String commentary,
            @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss") LocalDateTime timestamp) {}
}
