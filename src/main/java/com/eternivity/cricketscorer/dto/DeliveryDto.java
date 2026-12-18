package com.eternivity.cricketscorer.dto;

import lombok.Data;
import java.time.LocalDateTime;
import java.util.UUID;

public class DeliveryDto {
    @Data
    public static class Request {
        private UUID eventId;
        private UUID matchId;
        private UUID inningsId;
        private Long expectedMatchVersion;
        private Integer sequenceNumber;
        private Integer overNumber;
        private UUID strikerId;
        private UUID nonStrikerId;
        private UUID bowlerId;
        private Integer batterRuns;
        private String extraType;
        private Integer extraRuns;
        private Integer penaltyRuns;
        private Boolean wicket;
        private String dismissalType;
        private UUID dismissedPlayerId;
        private UUID fielderId;
        private String commentary;
        private Integer eventVersion;
    }

    @Data
    public static class Response {
        private UUID id;
        private UUID eventId;
        private UUID matchId;
        private UUID inningsId;
        private Integer sequenceNumber;
        private Integer overNumber;
        private UUID strikerId;
        private UUID nonStrikerId;
        private UUID bowlerId;
        private Integer batterRuns;
        private String extraType;
        private Integer extraRuns;
        private Integer penaltyRuns;
        private Boolean wicket;
        private String dismissalType;
        private UUID dismissedPlayerId;
        private UUID fielderId;
        private String commentary;
        private Integer eventVersion;
        private LocalDateTime timestamp;
        private LocalDateTime createdAt;
        private LocalDateTime updatedAt;
    }
}
