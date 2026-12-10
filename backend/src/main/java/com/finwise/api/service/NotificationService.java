package com.finwise.api.service;

import com.finwise.api.domain.Notification;
import com.finwise.api.domain.User;
import com.finwise.api.repository.NotificationRepository;
import com.finwise.api.web.ApiDtos.NotificationView;
import com.finwise.api.web.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class NotificationService {
    private final NotificationRepository repository;
    private final CurrentUserService currentUserService;

    public void create(User user, String type, String title, String body) {
        Notification notification = new Notification();
        notification.setUser(user);
        notification.setType(type);
        notification.setTitle(title);
        notification.setBody(body);
        repository.save(notification);
    }

    @Transactional(readOnly = true)
    public List<NotificationView> list() {
        return repository.findTop30ByUserEmailIgnoreCaseOrderByCreatedAtDesc(currentUserService.current().getEmail())
                .stream().map(this::view).toList();
    }

    @Transactional
    public NotificationView markRead(UUID id) {
        User user = currentUserService.current();
        Notification notification = repository.findById(id)
                .filter(value -> value.getUser().getId().equals(user.getId()))
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Уведомление не найдено"));
        notification.setRead(true);
        return view(repository.save(notification));
    }

    public long unread(String email) {
        return repository.countByUserEmailIgnoreCaseAndReadFalse(email);
    }

    private NotificationView view(Notification value) {
        return new NotificationView(value.getId(), value.getType(), value.getTitle(), value.getBody(),
                value.isRead(), value.getCreatedAt());
    }
}

