package com.finwise.api.web;

import com.finwise.api.service.AuthService;
import com.finwise.api.service.CurrentUserService;
import com.finwise.api.web.ApiDtos.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {
    private final AuthService authService;
    private final CurrentUserService currentUserService;

    @PostMapping("/register")
    AuthResponse register(@Valid @RequestBody RegisterRequest request) {
        return authService.register(request);
    }

    @PostMapping("/login")
    AuthResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }

    @GetMapping("/me")
    UserView me() {
        return authService.view(currentUserService.current());
    }

    @PatchMapping("/profile")
    UserView updateProfile(@Valid @RequestBody ProfileUpdateRequest request) {
        return authService.updateProfile(request);
    }

    @PatchMapping("/password")
    UserView changePassword(@Valid @RequestBody PasswordChangeRequest request) {
        return authService.changePassword(request);
    }

    @PutMapping("/avatar")
    UserView updateAvatar(@Valid @RequestBody AvatarUpdateRequest request) {
        return authService.updateAvatar(request);
    }
}

