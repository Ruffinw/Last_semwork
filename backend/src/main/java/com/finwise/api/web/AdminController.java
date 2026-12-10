package com.finwise.api.web;

import com.finwise.api.service.AdminService;
import com.finwise.api.web.ApiDtos.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminController {
    private final AdminService service;

    @GetMapping("/stats")
    AdminStatsView stats() { return service.stats(); }

    @GetMapping("/users")
    List<UserView> users() { return service.users(); }

    @GetMapping("/spaces")
    List<AdminSpaceView> spaces() { return service.spaces(); }

    @PatchMapping("/users/{userId}")
    UserView updateUser(@PathVariable UUID userId, @Valid @RequestBody AdminUserUpdateRequest request) {
        return service.updateUser(userId, request);
    }

    @PatchMapping("/users/{userId}/lock")
    UserView lock(@PathVariable UUID userId, @Valid @RequestBody LockRequest request) {
        return service.lock(userId, request.locked());
    }
}

