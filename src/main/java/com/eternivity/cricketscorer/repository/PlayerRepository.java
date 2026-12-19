package com.eternivity.cricketscorer.repository;

import com.eternivity.cricketscorer.model.Player;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface PlayerRepository extends JpaRepository<Player, UUID> {
    List<Player> findByOwnerIdAndDeletedFalseOrderByFullName(String ownerId);
    Optional<Player> findByOwnerIdAndIdAndDeletedFalse(String ownerId, UUID id);
    Optional<Player> findByOwnerIdAndFullNameIgnoreCaseAndDeletedFalse(String ownerId, String fullName);
    boolean existsByOwnerIdAndFullNameIgnoreCaseAndDeletedFalse(String ownerId, String fullName);
    List<Player> findByOwnerIdAndIdInAndDeletedFalse(String ownerId, java.util.Collection<UUID> ids);
    Optional<Player> findByOwnerIdAndClientRef(String ownerId, String clientRef);
}
