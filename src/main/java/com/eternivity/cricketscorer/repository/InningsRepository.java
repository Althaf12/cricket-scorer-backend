package com.eternivity.cricketscorer.repository;

import com.eternivity.cricketscorer.model.Innings;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface InningsRepository extends JpaRepository<Innings, UUID> {
    List<Innings> findByMatch_IdInOrderByInningsNumberAsc(Collection<UUID> matchIds);
}
