package com.eternivity.cricketscorer.repository;

import com.eternivity.cricketscorer.model.TournamentTeam;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface TournamentTeamRepository extends JpaRepository<TournamentTeam, UUID> {
    List<TournamentTeam> findByTournament_Id(UUID tournamentId);
    Optional<TournamentTeam> findByTournament_IdAndTeam_Id(UUID tournamentId, UUID teamId);
    boolean existsByTournament_IdAndTeam_Id(UUID tournamentId, UUID teamId);
    void deleteByTournament_Id(UUID tournamentId);
}