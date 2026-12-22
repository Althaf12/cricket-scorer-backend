package com.eternivity.cricketscorer.service;

import com.eternivity.cricketscorer.model.Match;
import com.eternivity.cricketscorer.model.MatchPlayer;
import com.eternivity.cricketscorer.repository.MatchPlayerRepository;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Who plays in a match. A full match has the squad that was picked; a quick match has stand-ins,
 * "Player 1" to "Player N" for each side, made up from the match id so they are the same every time.
 */
@Component
public class Squads {

    private final MatchPlayerRepository squads;

    public Squads(MatchPlayerRepository squads) {
        this.squads = squads;
    }

    /** Team A first, each side in batting order. */
    public List<MatchPlayer> of(Match match) {
        if (!match.isQuick()) return squads.findByMatchIdOrderByBattingOrderAsc(match.getId());
        List<MatchPlayer> standIns = new ArrayList<>();
        for (UUID team : List.of(match.getTeamAId(), match.getTeamBId())) {
            for (int n = 1; n <= match.getPlayersPerTeam(); n++) {
                standIns.add(new MatchPlayer(null, match.getId(), team, standIn(match.getId(), team, n), "Player " + n, n,
                        false, false, false));
            }
        }
        return standIns;
    }

    /** The id of stand-in number n (from 1) for one side of a quick match. */
    public static UUID standIn(UUID matchId, UUID teamId, int n) {
        return UUID.nameUUIDFromBytes((matchId + ":" + teamId + ":" + n).getBytes(StandardCharsets.UTF_8));
    }
}
