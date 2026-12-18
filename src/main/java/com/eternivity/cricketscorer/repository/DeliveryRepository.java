package com.eternivity.cricketscorer.repository;

import com.eternivity.cricketscorer.model.Delivery;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface DeliveryRepository extends JpaRepository<Delivery, UUID> {
    List<Delivery> findByInningsIdOrderBySequenceNumberAsc(UUID inningsId);
    List<Delivery> findByMatchIdOrderBySequenceNumberAsc(UUID matchId);
    Optional<Delivery> findByEventId(UUID eventId);
    Optional<Delivery> findByInningsIdOrderBySequenceNumberDesc(UUID inningsId);
    long countByInningsId(UUID inningsId);
}