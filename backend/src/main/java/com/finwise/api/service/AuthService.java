package com.finwise.api.service;

import com.finwise.api.domain.DomainEnums.UserStatus;
import com.finwise.api.domain.Role;
import com.finwise.api.domain.User;
import com.finwise.api.repository.RoleRepository;
import com.finwise.api.repository.SpaceMemberRepository;
import com.finwise.api.repository.UserRepository;
import com.finwise.api.security.JwtService;
import com.finwise.api.web.ApiDtos.*;
import com.finwise.api.web.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AuthService {
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final SpaceMemberRepository memberRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final SpaceService spaceService;
    private final CurrentUserService currentUserService;
    private final AuditService auditService;

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String email = normalize(request.email());
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new ApiException(HttpStatus.CONFLICT, "Учётная запись с таким email уже существует");
        }
        Role ownerRole = roleRepository.findByCode("ROLE_OWNER").orElseThrow();
        User user = new User();
        user.setEmail(email);
        user.setDisplayName(request.displayName().trim());
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setRoles(new LinkedHashSet<>());
        user.getRoles().add(ownerRole);
        userRepository.save(user);
        var space = spaceService.createOwned(user, "Личные финансы", "BYN");
        return response(user, space.getId());
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        User user = userRepository.findByEmailIgnoreCase(normalize(request.email()))
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Неверный email или пароль"));
        if (user.getStatus() == UserStatus.LOCKED) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Учётная запись заблокирована администратором");
        }
        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Неверный email или пароль");
        }
        UUID defaultSpace = memberRepository.findByUserEmailIgnoreCaseOrderByJoinedAtAsc(user.getEmail()).stream()
                .findFirst().map(member -> member.getSpace().getId()).orElse(null);
        return response(user, defaultSpace);
    }

    public UserView view(User user) {
        return new UserView(user.getId(), user.getEmail(), user.getDisplayName(), user.getAvatarData(), user.getStatus(),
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
            throw new ApiException(HttpStatus.BAD_REQUEST, "Текущий пароль указан неверно");
        }
        if (passwordEncoder.matches(request.newPassword(), user.getPasswordHash())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Новый пароль должен отличаться от текущего");
        }
        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        userRepository.save(user);
        auditService.record(user, null, "PASSWORD_CHANGED", "Пользователь изменил пароль");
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
        user.setAvatarData(avatar == null || avatar.isBlank() ? null : avatar);
        userRepository.save(user);
        auditService.record(user, null, "AVATAR_UPDATED", user.getAvatarData() == null ? "Аватар удалён" : "Аватар обновлён");
        return view(user);
    }

    private AuthResponse response(User user, UUID defaultSpaceId) {
        return new AuthResponse(jwtService.issue(user), view(user), defaultSpaceId);
    }

    private String normalize(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}

