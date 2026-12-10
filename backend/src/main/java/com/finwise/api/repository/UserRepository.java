package com.finwise.api.repository;

import com.finwise.api.domain.User;
import com.finwise.api.domain.DomainEnums.UserStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UserRepository extends JpaRepository<User, UUID> {
    Optional<User> findByEmailIgnoreCase(String email);
    boolean existsByEmailIgnoreCase(String email);
    long countByStatus(UserStatus status);

    @Query("select r.code, count(distinct u.id) from User u join u.roles r group by r.code order by r.code")
    List<Object[]> countUsersByRole();
}

