package com.eternivity.cricketscorer.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.UUID;

/**
 * Data a guest collected on their device. ids are the device's own; the server assigns new ones and
 * remembers the device id as clientRef, so sending the same data twice does not duplicate it.
 */
public final class ImportDto {

    private ImportDto() {}

    public record Request(
            @NotNull @Size(max = 500) @Valid List<PlayerItem> players,
            @NotNull @Size(max = 100) @Valid List<TeamItem> teams,
            @NotNull @Size(max = 50) @Valid List<TournamentItem> tournaments,
            @NotNull @Size(max = 50) @Valid List<MatchItem> matches) {}

    public record PlayerItem(@NotNull UUID id, @NotNull @Valid PlayerDto.Request data) {}

    public record TeamItem(@NotNull UUID id, @NotNull @Valid TeamDto.Request data,
                           @NotNull @Valid List<TeamDto.Member> players) {}

    public record TournamentItem(@NotNull UUID id, @NotNull @Valid TournamentDto.Request data, @NotNull List<UUID> teamIds) {}

    /**
     * finalStatus is ABANDONED, NO_RESULT or TIE when the result did not come from the balls alone.
     * For a quick match, the device's stand-in ids for each side in batting order.
     */
    public record MatchItem(@NotNull UUID id, @NotNull @Valid MatchRequest data,
                            @NotNull @Size(max = 12) @Valid List<InningsItem> innings, String finalStatus,
                            @Size(max = 11) List<UUID> teamAStandIns, @Size(max = 11) List<UUID> teamBStandIns) {}

    /** lastManStands may be left out when it is the same as the match's. */
    public record InningsItem(@NotNull UUID strikerId, @NotNull UUID nonStrikerId, @NotNull UUID bowlerId,
                              Boolean lastManStands, boolean endedEarly, @NotNull @Size(max = 1000) @Valid List<ScoringRequests.BallRequest> balls) {}

    /** outcome: CREATED, EXISTING (already there under this id or name) or FAILED. */
    public record Result(@NotBlank String type, UUID id, UUID serverId, String outcome, String message) {}
}
