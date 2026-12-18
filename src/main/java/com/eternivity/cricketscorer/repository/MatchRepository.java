package com.eternivity.cricketscorer.repository;

import com.eternivity.cricketscorer.model.Match;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface MatchRepository extends JpaRepository<Match, UUID> {
    List<Match> findByOwnerIdAndDeletedFalseOrderByCreatedAtDesc(String ownerId);
    Optional<Match> findByOwnerIdAndIdAndDeletedFalse(String ownerId, UUID id);
    Optional<Match> findByIdAndDeletedFalse(UUID id);
}