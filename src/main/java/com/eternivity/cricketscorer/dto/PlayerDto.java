package com.eternivity.cricketscorer.dto;

import lombok.Data;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

public class PlayerDto {
    @Data
    public static class Request {
        private String fullName;
        private String displayName;
        private String profileImageUrl;
        private String battingStyle;
        private String bowlingStyle;
        private String primaryRole;
        private String jerseyNumber;
        private LocalDate dateOfBirth;
        private String notes;
    }

    @Data
    public static class Response {
        private UUID id;
        private String ownerId;
        private String fullName;
        private String displayName;
        private String profileImageUrl;
        private String battingStyle;
        private String bowlingStyle;
        private String primaryRole;
        private String jerseyNumber;
        private LocalDate dateOfBirth;
        private String notes;
        private LocalDateTime createdAt;
        private LocalDateTime updatedAt;
    }
}
