package com.finwise.api.service;

import com.finwise.api.domain.DomainEnums.UserStatus;
import com.finwise.api.domain.Role;
import com.finwise.api.domain.User;
import com.finwise.api.domain.UserAvatar;
import com.finwise.api.repository.RoleRepository;
import com.finwise.api.repository.SpaceMemberRepository;
import com.finwise.api.repository.UserRepository;
import com.finwise.api.repository.UserAvatarRepository;
import com.finwise.api.security.JwtService;
import com.finwise.api.web.ApiDtos.AuthResponse;
import com.finwise.api.web.ApiDtos.AvatarUpdateRequest;
import com.finwise.api.web.ApiDtos.LoginRequest;
import com.finwise.api.web.ApiDtos.PasswordChangeRequest;
import com.finwise.api.web.ApiDtos.ProfileUpdateRequest;
import com.finwise.api.web.ApiDtos.RegisterRequest;
import com.finwise.api.web.ApiDtos.UserView;
import com.finwise.api.web.ApiException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class AuthService {
    private final UserRepository userRepository;
    private final UserAvatarRepository avatarRepository;
    private final RoleRepository roleRepository;
    private final SpaceMemberRepository memberRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final SpaceService spaceService;
    private final CurrentUserService currentUserService;
    private final AuditService auditService;

    /**
     * При регистрации пользователь получает роль ROLE_OWNER и личное пространство с правом OWNER.
     * Права в других пространствах назначаются отдельно.
     */
    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String email = normalize(request.email());
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new ApiException(HttpStatus.CONFLICT, "Учётная запись с таким email уже существует");
        }
        Role ownerRole = roleRepository.findByCode("ROLE_OWNER")
                .orElseThrow(() -> new ApiException(HttpStatus.INTERNAL_SERVER_ERROR,
                        "Не настроена роль владельца финансового пространства"));
        User user = new User();
        user.setEmail(email);
        user.setDisplayName(request.displayName().trim());
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setRoles(new LinkedHashSet<>());
        user.getRoles().add(ownerRole);
        userRepository.save(user);
        var space = spaceService.createOwned(user, "Личные финансы", "BYN");
        log.info("Registered user {} with initial personal space", user.getId());
        return response(user, space.getId());
    }

    /** Пространством по умолчанию становится первое, к которому присоединился пользователь. */
    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        User user = userRepository.findByEmailIgnoreCase(normalize(request.email()))
                .orElseThrow(() -> {
                    log.warn("Login failed: invalid credentials");
                    return new ApiException(HttpStatus.UNAUTHORIZED, "Неверный email или пароль");
                });
        if (user.getStatus() == UserStatus.LOCKED) {
            log.warn("Login rejected for locked user {}", user.getId());
            throw new ApiException(HttpStatus.FORBIDDEN, "Учётная запись заблокирована администратором");
        }
        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            log.warn("Login failed for user {}: invalid credentials", user.getId());
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Неверный email или пароль");
        }
        UUID defaultSpace = memberRepository.findByUserEmailIgnoreCaseOrderByJoinedAtAsc(user.getEmail()).stream()
                .findFirst().map(member -> member.getSpace().getId()).orElse(null);
        log.info("Login succeeded for user {}", user.getId());
        return response(user, defaultSpace);
    }

    public UserView view(User user) {
        String avatar = avatarRepository.findById(user.getId()).map(UserAvatar::getAvatarData).orElse(null);
        return new UserView(user.getId(), user.getEmail(), user.getDisplayName(), avatar, user.getStatus(),
                user.getRoles().stream().map(Role::getCode).collect(java.util.stream.Collectors.toSet()), user.getCreatedAt());
    }

    @Transactional
    public UserView updateProfile(ProfileUpdateRequest request) {
        User user = currentUserService.current();
        user.setDisplayName(request.displayName().trim());
        userRepository.save(user);
        auditService.record(user, null, "PROFILE_UPDATED", "Изменено отображаемое имя");
        return view(user);
    }

    @Transactional
    public UserView changePassword(PasswordChangeRequest request) {
        User user = currentUserService.current();
        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            log.warn("Password change rejected for user {}: current password is incorrect", user.getId());
            throw new ApiException(HttpStatus.BAD_REQUEST, "Текущий пароль указан неверно");
        }
        if (passwordEncoder.matches(request.newPassword(), user.getPasswordHash())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Новый пароль должен отличаться от текущего");
        }
        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        // Смена версии отзывает все ранее выданные токены.
        user.setTokenVersion(user.getTokenVersion() + 1);
        userRepository.save(user);
        auditService.record(user, null, "PASSWORD_CHANGED", "Пользователь изменил пароль");
        log.info("Password changed and existing tokens revoked for user {}", user.getId());
        return view(user);
    }

    @Transactional
    public UserView updateAvatar(AvatarUpdateRequest request) {
        User user = currentUserService.current();
        String avatar = request.avatarData();
        if (avatar != null && !avatar.isBlank()
                && !(avatar.startsWith("data:image/png;base64,")
                || avatar.startsWith("data:image/jpeg;base64,")
                || avatar.startsWith("data:image/webp;base64,"))) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Поддерживаются изображения PNG, JPEG и WebP");
        }
        if (avatar == null || avatar.isBlank()) {
            avatarRepository.deleteById(user.getId());
        } else {
            UserAvatar stored = avatarRepository.findById(user.getId()).orElseGet(UserAvatar::new);
            stored.setUserId(user.getId());
            stored.setAvatarData(avatar);
            avatarRepository.save(stored);
        }
        auditService.record(user, null, "AVATAR_UPDATED", avatar == null || avatar.isBlank() ? "Аватар удалён" : "Аватар обновлён");
        return view(user);
    }

    private AuthResponse response(User user, UUID defaultSpaceId) {
        return new AuthResponse(jwtService.issue(user), view(user), defaultSpaceId);
    }

    private String normalize(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}

