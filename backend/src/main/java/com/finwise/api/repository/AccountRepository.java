package com.finwise.api.repository;

import com.finwise.api.domain.Account;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public interface AccountRepository extends JpaRepository<Account, UUID> {
    List<Account> findBySpaceIdAndArchivedFalseOrderByCreatedAtAsc(UUID spaceId);

    long countBySpaceId(UUID spaceId);

    @Query("select coalesce(sum(a.balance), 0) from Account a where a.space.id = :spaceId and a.archived = false")
    BigDecimal totalBalance(UUID spaceId);
}

