package com.eternivity.cricketscorer.model;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * An innings within a match. Tracks batting/bowling teams and the running total.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "cricket_innings",
       uniqueConstraints = @UniqueConstraint(columnNames = {"match_id", "innings_number"}))
public class Innings {

    @Id
    /** Chosen by the client, so deliveries scored offline can refer to it. */
    @Column(name = "innings_id")
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "match_id", nullable = false)
    private Match match;

    @Column(name = "batting_team_id", nullable = false)
    private UUID battingTeamId;

    @Column(name = "bowling_team_id", nullable = false)
    private UUID bowlingTeamId;

    @Column(name = "innings_number", nullable = false)
    private int inningsNumber;

    @Column(name = "status", nullable = false, length = 20)
    private String status;

    @Column(name = "total_runs", nullable = false)
    private int totalRuns = 0;

    @Column(name = "wickets_lost", nullable = false)
    private int wicketsLost = 0;

    @Column(name = "legal_balls", nullable = false)
    private int legalBalls = 0;

    @Column(name = "target")
    private Integer target;

    @Column(name = "is_super_over", nullable = false)
    private boolean superOver = false;
    @Column(name = "last_man_stands", nullable = false)
    private boolean lastManStands = false;
    @Column(name = "current_striker_id")
    private UUID currentStrikerId;
    @Column(name = "current_non_striker_id")
    private UUID currentNonStrikerId;
    @Column(name = "current_bowler_id")
    private UUID currentBowlerId;

    @Column(name = "created_at", nullable = false)
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime updatedAt;

    @PrePersist
    public void prePersist() {
        LocalDateTime now = LocalDateTime.now();
        if (this.createdAt == null) this.createdAt = now;
        if (this.updatedAt == null) this.updatedAt = now;
        if (this.status == null) this.status = "NOT_STARTED";
    }

    @PreUpdate
    public void preUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}