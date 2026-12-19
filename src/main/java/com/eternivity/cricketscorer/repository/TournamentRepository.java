package com.eternivity.cricketscorer.repository;

import com.eternivity.cricketscorer.model.Tournament;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface TournamentRepository extends JpaRepository<Tournament, UUID> {
    List<Tournament> findByOwnerIdAndDeletedFalseOrderByCreatedAtDesc(String ownerId);
    Optional<Tournament> findByOwnerIdAndIdAndDeletedFalse(String ownerId, UUID id);
    Optional<Tournament> findByOwnerIdAndNameIgnoreCaseAndDeletedFalse(String ownerId, String name);
    boolean existsByOwnerIdAndNameIgnoreCaseAndDeletedFalse(String ownerId, String name);
    Optional<Tournament> findByOwnerIdAndClientRef(String ownerId, String clientRef);
}
