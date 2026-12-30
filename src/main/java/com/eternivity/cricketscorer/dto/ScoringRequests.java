package com.eternivity.cricketscorer.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

/** Bodies of the scoring calls. expectedVersion is the match version the scorer was looking at. */
public final class ScoringRequests {

    private ScoringRequests() {}

    /** inningsId is chosen by the client so that play can continue offline. */
    public record StartInnings(@NotNull Long expectedVersion, @NotNull UUID inningsId,
                               @NotNull UUID strikerId, @NotNull UUID nonStrikerId, @NotNull UUID bowlerId) {}

    /** bowlerId may be null between overs, and nonStrikerId when the last batter is on their own. */
    public record OnField(@NotNull Long expectedVersion,
                          @NotNull UUID strikerId, UUID nonStrikerId, UUID bowlerId) {}

    public record BallRequest(
            @NotNull Long expectedVersion, @NotNull UUID eventId, @NotNull UUID inningsId,
            @NotNull UUID strikerId, UUID nonStrikerId, @NotNull UUID bowlerId,
            int batterRuns, boolean boundary, @NotNull String extraType, int extraRuns,
            String secondaryExtraType, int penaltyRuns,
            String dismissalType, UUID dismissedPlayerId, UUID fielderId,
            @Size(max = 500) String commentary) {}

    /** eventId is the ball to remove; null removes an innings that has no balls yet. */
    public record Undo(@NotNull Long expectedVersion, UUID eventId) {}

    /** Whether the last batter carries on alone in every innings. Settled by the first. */
    public record LastBatter(@NotNull Long expectedVersion, @NotNull Boolean playsOn) {}

    /** A new length for both innings. maxOversPerBowler is null when there is no limit. */
    public record ChangeOvers(@NotNull Long expectedVersion, @NotNull @Min(1) @Max(50) Integer overs,
                              @Min(1) @Max(50) Integer maxOversPerBowler) {}

    public record Versioned(@NotNull Long expectedVersion) {}

    public record ChangeStatus(@NotNull Long expectedVersion, @NotNull String status) {}
}
