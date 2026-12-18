package com.eternivity.cricketscorer.dto;

import lombok.Data;
import java.time.LocalDateTime;
import java.util.UUID;

public class InningsDto {
    @Data
    public static class Request {
        private UUID battingTeamId;
        private UUID bowlingTeamId;
        private Integer inningsNumber;
        private String status;
        private Integer target;
    }

    @Data
    public static class Response {
        private UUID id;
        private UUID matchId;
        private UUID battingTeamId;
        private UUID bowlingTeamId;
        private Integer inningsNumber;
        private String status;
        private Integer totalRuns;
        private Integer wicketsLost;
        private Integer legalBalls;
        private Integer target;
        private LocalDateTime createdAt;
        private LocalDateTime updatedAt;
    }
}
