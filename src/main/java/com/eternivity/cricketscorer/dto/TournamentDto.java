package com.eternivity.cricketscorer.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public final class TournamentDto {

    private TournamentDto() {}

    public record Request(
            @NotBlank @Size(max = 100) String name,
            @Size(max = 1000) String description,
            @Size(max = 500) @Pattern(regexp = "https?://.+") String logoUrl,
            LocalDate startDate,
            LocalDate endDate,
            @Size(max = 200) String venue,
            String format,
            String status,
            @Min(0) @Max(20) Integer pointsWin,
            @Min(0) @Max(20) Integer pointsTie,
            @Min(0) @Max(20) Integer pointsNoResult,
            @Min(0) @Max(20) Integer pointsLoss) {}

    public record Response(UUID id, String name, String description, String logoUrl, LocalDate startDate, LocalDate endDate,
                           String venue, String format, String status,
                           int pointsWin, int pointsTie, int pointsNoResult, int pointsLoss, List<UUID> teamIds,
                           @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss") LocalDateTime createdAt) {}

    /** Sorted best first. Overs are given in balls so no precision is lost. */
    public record Standing(UUID teamId, String teamName, int played, int won, int lost, int tied, int noResult,
                           int points, int runsFor, int ballsFor, int runsAgainst, int ballsAgainst, double netRunRate) {}
}
