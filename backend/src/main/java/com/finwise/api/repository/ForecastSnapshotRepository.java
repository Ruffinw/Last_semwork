package com.finwise.api.repository;

import com.finwise.api.domain.ForecastSnapshot;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface ForecastSnapshotRepository extends JpaRepository<ForecastSnapshot, UUID> {
    Optional<ForecastSnapshot> findTopBySpaceIdOrderByCreatedAtDesc(UUID spaceId);
}

