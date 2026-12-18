package com.eternivity.cricketscorer.repository;

import com.eternivity.cricketscorer.model.TeamPlayer;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface TeamPlayerRepository extends JpaRepository<TeamPlayer, UUID> {
    List<TeamPlayer> findByTeam_IdAndActiveTrue(UUID teamId);
    List<TeamPlayer> findByTeam_Id(UUID teamId);
    Optional<TeamPlayer> findByTeam_IdAndPlayer_Id(UUID teamId, UUID playerId);
    boolean existsByTeam_IdAndPlayer_Id(UUID teamId, UUID playerId);
    void deleteByTeam_Id(UUID teamId);
}