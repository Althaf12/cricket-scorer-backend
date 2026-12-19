package com.eternivity.cricketscorer.model;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * A single ball-by-ball delivery event. Events are stored, not just totals;
 * the scorecard is derived from the event history.
 *
 * eventId is a client-generated UUID for idempotency: duplicate submissions
 * of the same eventId are rejected.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "cricket_delivery",
       uniqueConstraints = @UniqueConstraint(columnNames = {"event_id"}))
public class Delivery {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "delivery_id")
    private UUID id;

    /** Client-generated unique event ID for idempotency. */
    @Column(name = "event_id", nullable = false, length = 36, unique = true)
    private UUID eventId;

    @Column(name = "match_id", nullable = false)
    private UUID matchId;

    @Column(name = "innings_id", nullable = false)
    private UUID inningsId;

    @Column(name = "sequence_number", nullable = false)
    private int sequenceNumber;

    @Column(name = "over_number", nullable = false)
    private int overNumber;

    @Column(name = "striker_id", nullable = false)
    private UUID strikerId;

    /** Null when the last batter was on their own. */
    @Column(name = "non_striker_id")
    private UUID nonStrikerId;

    @Column(name = "bowler_id", nullable = false)
    private UUID bowlerId;

    @Column(name = "batter_runs", nullable = false)
    private int batterRuns = 0;

    @Column(name = "extra_type", nullable = false, length = 20)
    private String extraType = "NONE";

    @Column(name = "extra_runs", nullable = false)
    private int extraRuns = 0;

    @Column(name = "penalty_runs", nullable = false)
    private int penaltyRuns = 0;

    @Column(name = "is_wicket", nullable = false)
    private boolean wicket = false;

    @Column(name = "dismissal_type", length = 30)
    private String dismissalType;

    @Column(name = "dismissed_player_id")
    private UUID dismissedPlayerId;

    @Column(name = "fielder_id")
    private UUID fielderId;

    @Column(name = "commentary", length = 500)
    private String commentary;

    @Column(name = "event_version", nullable = false)
    private int eventVersion = 1;

    @Column(name = "timestamp", nullable = false)
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime timestamp;

    @Column(name = "is_boundary", nullable = false)
    private boolean boundary = false;
    @Column(name = "is_free_hit", nullable = false)
    private boolean freeHit = false;
    @Column(name = "counts_as_ball", nullable = false)
    private boolean countsAsBall = true;
    @Column(name = "secondary_extra_type", length = 20)
    private String secondaryExtraType;

    @Column(name = "created_at", nullable = false)
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime updatedAt;

    @PrePersist
    public void prePersist() {
        LocalDateTime now = LocalDateTime.now();
        if (this.timestamp == null) this.timestamp = now;
        if (this.createdAt == null) this.createdAt = now;
        if (this.updatedAt == null) this.updatedAt = now;
    }

    @PreUpdate
    public void preUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}