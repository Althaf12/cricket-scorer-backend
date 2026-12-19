package com.eternivity.cricketscorer.repository;

import com.eternivity.cricketscorer.model.TeamPlayer;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface TeamPlayerRepository extends JpaRepository<TeamPlayer, UUID> {
    @EntityGraph(attributePaths = "player")
    List<TeamPlayer> findByTeam_IdIn(Collection<UUID> teamIds);
}
