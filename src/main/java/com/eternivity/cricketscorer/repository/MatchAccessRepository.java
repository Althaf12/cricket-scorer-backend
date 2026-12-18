package com.eternivity.cricketscorer.repository;

import com.eternivity.cricketscorer.model.MatchAccess;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface MatchAccessRepository extends JpaRepository<MatchAccess, UUID> {
    Optional<MatchAccess> findByMatch_Id(UUID matchId);
    Optional<MatchAccess> findByPublicViewingTokenHash(String publicViewingTokenHash);
    Optional<MatchAccess> findByScorerCredentialHash(String scorerCredentialHash);
}