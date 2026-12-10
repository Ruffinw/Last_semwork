package com.finwise.api.repository;

import com.finwise.api.domain.RecurringRule;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface RecurringRuleRepository extends JpaRepository<RecurringRule, UUID> {
    @EntityGraph(attributePaths = {"account", "category"})
    List<RecurringRule> findBySpaceIdOrderByNextRunDateAsc(UUID spaceId);

    @EntityGraph(attributePaths = {"space", "account", "category"})
    List<RecurringRule> findByActiveTrueAndNextRunDateLessThanEqual(LocalDate date);
}

