package com.finwise.api.service;

import com.finwise.api.domain.AuditEvent;
import com.finwise.api.domain.FinanceSpace;
import com.finwise.api.domain.User;
import com.finwise.api.repository.AuditEventRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AuditService {
    private final AuditEventRepository repository;

    public void record(User user, FinanceSpace space, String action, String details) {
        AuditEvent event = new AuditEvent();
        event.setUser(user);
        event.setSpace(space);
        event.setAction(action);
        event.setDetails(details);
        repository.save(event);
    }
}

