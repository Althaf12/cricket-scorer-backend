package com.eternivity.cricketscorer.repository;

import com.eternivity.cricketscorer.model.Innings;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface InningsRepository extends JpaRepository<Innings, UUID> {
    List<Innings> findByMatch_IdOrderByInningsNumberAsc(UUID matchId);
    Optional<Innings> findByMatch_IdAndInningsNumber(UUID matchId, int inningsNumber);
    Optional<Innings> findByMatch_IdAndStatusOrderByInningsNumberAsc(UUID matchId, String status);
}