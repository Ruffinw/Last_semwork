package com.finwise.api.web;

import com.finwise.api.service.NotificationService;
import com.finwise.api.web.ApiDtos.NotificationView;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
public class NotificationController {
    private final NotificationService service;

    @GetMapping
    List<NotificationView> list() { return service.list(); }

    @PatchMapping("/{id}/read")
    NotificationView markRead(@PathVariable UUID id) { return service.markRead(id); }
}

