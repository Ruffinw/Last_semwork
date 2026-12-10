package com.finwise.api.repository;

import com.finwise.api.domain.Goal;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface GoalRepository extends JpaRepository<Goal, UUID> {
    List<Goal> findBySpaceIdOrderByTargetDateAsc(UUID spaceId);
}

