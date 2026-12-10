package com.finwise.api.repository;

import com.finwise.api.domain.Category;
import com.finwise.api.domain.DomainEnums.TransactionType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CategoryRepository extends JpaRepository<Category, UUID> {
    List<Category> findBySpaceIdOrderByTypeAscNameAsc(UUID spaceId);
    List<Category> findBySpaceIdAndTypeOrderByNameAsc(UUID spaceId, TransactionType type);
    Optional<Category> findBySpaceIdAndNameIgnoreCaseAndType(UUID spaceId, String name, TransactionType type);
}

