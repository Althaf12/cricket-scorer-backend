package com.eternivity.cricketscorer.dto;

import lombok.Data;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

public class TournamentDto {
    @Data
    public static class Request {
        private String name;
        private String description;
        private String logoUrl;
        private LocalDate startDate;
        private LocalDate endDate;
        private String venue;
        private String format;
        private String status;
    }

    @Data
    public static class Response {
        private UUID id;
        private String ownerId;
        private String name;
        private String description;
        private String logoUrl;
        private LocalDate startDate;
        private LocalDate endDate;
        private String venue;
        private String format;
        private String status;
        private LocalDateTime createdAt;
        private LocalDateTime updatedAt;
    }
}
