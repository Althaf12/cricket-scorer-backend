package com.eternivity.cricketscorer.repository;

import com.eternivity.cricketscorer.model.Delivery;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface DeliveryRepository extends JpaRepository<Delivery, UUID> {
    List<Delivery> findByInningsIdInOrderBySequenceNumberAsc(Collection<UUID> inningsIds);
}
