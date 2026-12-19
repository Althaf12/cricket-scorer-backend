package com.eternivity.cricketscorer.repository;

import com.eternivity.cricketscorer.model.TournamentTeam;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface TournamentTeamRepository extends JpaRepository<TournamentTeam, UUID> {
    @EntityGraph(attributePaths = "team")
    List<TournamentTeam> findByTournament_IdIn(Collection<UUID> tournamentIds);
}
