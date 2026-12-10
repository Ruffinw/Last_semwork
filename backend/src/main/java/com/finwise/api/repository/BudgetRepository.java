package com.finwise.api.repository;

import com.finwise.api.domain.Budget;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface BudgetRepository extends JpaRepository<Budget, UUID> {
    @EntityGraph(attributePaths = "category")
    List<Budget> findBySpaceIdAndMonthStartOrderByCategoryNameAsc(UUID spaceId, LocalDate monthStart);
    Optional<Budget> findBySpaceIdAndCategoryIdAndMonthStart(UUID spaceId, UUID categoryId, LocalDate monthStart);
}

