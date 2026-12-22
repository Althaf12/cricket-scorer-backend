package com.eternivity.cricketscorer.model;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * A cricket match. Owned by an Eternivity user (or a guest scorer via match access).
 * The match carries a version counter used for optimistic concurrency on scoring mutations.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "cricket_match")
public class Match {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "match_id")
    private UUID id;

    @Column(name = "owner_id", length = 36)
    private String ownerId;

    @Column(name = "team_a_id", nullable = false)
    private UUID teamAId;

    @Column(name = "team_b_id", nullable = false)
    private UUID teamBId;

    @Column(name = "tournament_id")
    private UUID tournamentId;

    @Column(name = "match_format", nullable = false, length = 20)
    private String matchFormat;

    @Column(name = "overs_per_innings")
    private Integer oversPerInnings;

    @Column(name = "players_per_team")
    private Integer playersPerTeam;

    @Column(name = "max_overs_per_bowler")
    private Integer maxOversPerBowler;

    @Column(name = "balls_per_over", nullable = false)
    private int ballsPerOver = 6;

    @Column(name = "innings_count", nullable = false)
    private int inningsCount = 2;

    @Column(name = "allow_tie", nullable = false)
    private boolean allowTie = true;

    @Column(name = "super_over_enabled", nullable = false)
    private boolean superOverEnabled = false;

    @Column(name = "last_man_stands", nullable = false)
    private boolean lastManStands = false;

    /** Scored with team names only, by stand-in players. Fixed when the match is created. */
    @Column(name = "is_quick", nullable = false)
    private boolean quick = false;

    @Column(name = "ball_type", length = 20)
    private String ballType;

    @Column(name = "venue", length = 200)
    private String venue;

    @Column(name = "match_date")
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd")
    private LocalDate matchDate;

    @Column(name = "toss_winner_id")
    private UUID tossWinnerId;

    @Column(name = "toss_decision", length = 10)
    private String tossDecision;

    @Column(name = "status", nullable = false, length = 20)
    private String status;

    @Column(name = "current_innings", nullable = false)
    private int currentInnings = 0;

    @Column(name = "current_target")
    private Integer currentTarget;

    @Column(name = "match_result", length = 500)
    private String matchResult;

    @Column(name = "version", nullable = false)
    private long version = 0;

    @Column(name = "is_deleted", nullable = false)
    private boolean deleted = false;

    @Column(name = "title", length = 150)
    private String title;
    @Column(name = "stage", length = 30)
    private String stage;
    @Column(name = "match_number")
    private Integer matchNumber;
    @Column(name = "winner_team_id")
    private UUID winnerTeamId;
    @Column(name = "result_type", length = 20)
    private String resultType;
    @Column(name = "free_hit_enabled", nullable = false)
    private boolean freeHitEnabled = true;
    @Column(name = "wide_runs", nullable = false)
    private int wideRuns = 1;
    @Column(name = "no_ball_runs", nullable = false)
    private int noBallRuns = 1;
    @Column(name = "client_ref", length = 64)
    private String clientRef;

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
        if (this.status == null) this.status = "PLANNED";
    }

    @PreUpdate
    public void preUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}