package com.eternivity.cricketscorer.repository;

import com.eternivity.cricketscorer.model.MatchPlayer;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface MatchPlayerRepository extends JpaRepository<MatchPlayer, UUID> {
    List<MatchPlayer> findByMatchIdOrderByBattingOrderAsc(UUID matchId);
    List<MatchPlayer> findByPlayerId(UUID playerId);
}
