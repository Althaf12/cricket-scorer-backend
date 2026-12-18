package com.eternivity.cricketscorer.dto;

import lombok.Data;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

public class MatchDto {
    @Data
    public static class Request {
        private UUID teamAId;
        private UUID teamBId;
        private UUID tournamentId;
        private String matchFormat;
        private Integer oversPerInnings;
        private Integer playersPerTeam;
        private Integer maxOversPerBowler;
        private Integer ballsPerOver;
        private Integer inningsCount;
        private Boolean allowTie;
        private Boolean superOverEnabled;
        private String ballType;
        private String venue;
        private LocalDate matchDate;
        private UUID tossWinnerId;
        private String tossDecision;
    }

    @Data
    public static class Response {
        private UUID id;
        private String ownerId;
        private UUID teamAId;
        private UUID teamBId;
        private UUID tournamentId;
        private String matchFormat;
        private Integer oversPerInnings;
        private Integer playersPerTeam;
        private Integer maxOversPerBowler;
        private Integer ballsPerOver;
        private Integer inningsCount;
        private Boolean allowTie;
        private Boolean superOverEnabled;
        private String ballType;
        private String venue;
        private LocalDate matchDate;
        private UUID tossWinnerId;
        private String tossDecision;
        private String status;
        private Integer currentInnings;
        private Integer currentTarget;
        private String matchResult;
        private Long version;
        private LocalDateTime createdAt;
        private LocalDateTime updatedAt;
    }
}
