package com.eternivity.cricketscorer.repository;

import com.eternivity.cricketscorer.model.Team;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface TeamRepository extends JpaRepository<Team, UUID> {
    List<Team> findByOwnerIdAndDeletedFalseOrderByCreatedAtDesc(String ownerId);
    Optional<Team> findByOwnerIdAndIdAndDeletedFalse(String ownerId, UUID id);
    Optional<Team> findByOwnerIdAndNameIgnoreCaseAndDeletedFalse(String ownerId, String name);
    boolean existsByOwnerIdAndNameIgnoreCaseAndDeletedFalse(String ownerId, String name);
    Optional<Team> findByOwnerIdAndClientRef(String ownerId, String clientRef);
}
