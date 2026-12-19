package com.eternivity.cricketscorer.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.UUID;

/** One member of a side in one match. */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "cricket_match_player")
public class MatchPlayer {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "match_player_id")
    private UUID id;

    @Column(name = "match_id", nullable = false)
    private UUID matchId;

    @Column(name = "team_id", nullable = false)
    private UUID teamId;

    @Column(name = "player_id", nullable = false)
    private UUID playerId;

    /** Name at the time of the match, so later renames do not alter old scorecards. */
    @Column(name = "player_name", nullable = false, length = 100)
    private String playerName;

    @Column(name = "batting_order", nullable = false)
    private int battingOrder;

    @Column(name = "is_captain", nullable = false)
    private boolean captain;

    @Column(name = "is_keeper", nullable = false)
    private boolean keeper;

    @Column(name = "is_substitute", nullable = false)
    private boolean substitute;
}
