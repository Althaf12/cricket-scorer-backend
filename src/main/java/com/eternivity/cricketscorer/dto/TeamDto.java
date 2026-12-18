package com.eternivity.cricketscorer.dto;

import lombok.Data;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

public class TeamDto {
    @Data
    public static class Request {
        private String name;
        private String shortName;
        private String description;
        private String logoUrl;
        private String homeGround;
    }

    @Data
    public static class Response {
        private UUID id;
        private String ownerId;
        private String name;
        private String shortName;
        private String description;
        private String logoUrl;
        private String homeGround;
        private LocalDateTime createdAt;
        private LocalDateTime updatedAt;
    }
}
