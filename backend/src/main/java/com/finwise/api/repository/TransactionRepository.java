package com.finwise.api.repository;

import com.finwise.api.domain.Transaction;
import com.finwise.api.domain.DomainEnums.TransactionType;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public interface TransactionRepository extends JpaRepository<Transaction, UUID> {
    long countBySpaceId(UUID spaceId);

    @EntityGraph(attributePaths = {"account", "transferAccount", "category", "createdBy"})
    List<Transaction> findBySpaceIdAndOccurredAtBetween(UUID spaceId, OffsetDateTime from, OffsetDateTime to, Sort sort);

    @Query("select coalesce(sum(t.amount), 0) from Transaction t where t.space.id = :spaceId and t.type = :type and t.occurredAt >= :from and t.occurredAt < :to")
    BigDecimal sumByType(UUID spaceId, TransactionType type, OffsetDateTime from, OffsetDateTime to);

    @Query("select t.category.name, t.category.color, sum(t.amount) from Transaction t join t.category c where t.space.id = :spaceId and t.type = :type and t.occurredAt >= :from and t.occurredAt < :to group by t.category.name, t.category.color order by sum(t.amount) desc")
    List<Object[]> totalsByCategory(UUID spaceId, TransactionType type, OffsetDateTime from, OffsetDateTime to);

    @Query("select coalesce(sum(t.amount), 0) from Transaction t where t.space.id = :spaceId and t.category.id = :categoryId and t.type = :type and t.occurredAt >= :from and t.occurredAt < :to")
    BigDecimal categoryTotal(UUID spaceId, UUID categoryId, TransactionType type, OffsetDateTime from, OffsetDateTime to);

    @Query("select t from Transaction t join fetch t.account left join fetch t.category where t.space.id = :spaceId and t.type <> 'TRANSFER' and t.occurredAt >= :from order by t.occurredAt asc")
    List<Transaction> analyticalHistory(UUID spaceId, OffsetDateTime from);
}

