package com.eternivity.cricketscorer.repository;

import com.eternivity.cricketscorer.model.Match;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MatchRepository extends JpaRepository<Match, UUID> {
    List<Match> findByOwnerIdAndDeletedFalseOrderByCreatedAtDesc(String ownerId);
    List<Match> findByOwnerIdAndTournamentIdAndDeletedFalse(String ownerId, UUID tournamentId);
    Optional<Match> findByOwnerIdAndIdAndDeletedFalse(String ownerId, UUID id);
    Optional<Match> findByIdAndDeletedFalse(UUID id);
    Optional<Match> findByOwnerIdAndClientRef(String ownerId, String clientRef);

    /** Holds the row so that scoring calls for one match run one at a time. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select m from Match m where m.ownerId = :ownerId and m.id = :id and m.deleted = false")
    Optional<Match> findForUpdate(String ownerId, UUID id);
}
