package com.finwise.api.repository;

import com.finwise.api.domain.FinanceSpace;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface FinanceSpaceRepository extends JpaRepository<FinanceSpace, UUID> {
    long countByOwnerId(UUID ownerId);
}

