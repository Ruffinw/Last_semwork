package com.finwise.api.repository;

import com.finwise.api.domain.Notification;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface NotificationRepository extends JpaRepository<Notification, UUID> {
    List<Notification> findTop30ByUserEmailIgnoreCaseOrderByCreatedAtDesc(String email);
    long countByUserEmailIgnoreCaseAndReadFalse(String email);
}

