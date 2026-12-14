package com.finwise.api.service;

import com.finwise.api.domain.DomainEnums.UserStatus;
import com.finwise.api.domain.Role;
import com.finwise.api.domain.User;
import com.finwise.api.repository.*;
import com.finwise.api.web.ApiDtos.*;
import com.finwise.api.web.ApiException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class AdminService {
    private final UserRepository userRepository;
    private final UserAvatarRepository avatarRepository;
    private final FinanceSpaceRepository spaceRepository;
    private final SpaceMemberRepository memberRepository;
    private final AccountRepository accountRepository;
    private final TransactionRepository transactionRepository;
    private final RoleRepository roleRepository;
    private final AuditEventRepository auditRepository;
    private final CurrentUserService currentUserService;
    private final AuditService auditService;
    private final PasswordEncoder passwordEncoder;

    @Transactional(readOnly = true)
    public AdminStatsView stats() {
        List<RoleCountView> roles = userRepository.countUsersByRole().stream()
                .map(row -> new RoleCountView((String) row[0], (Long) row[1])).toList();
        List<AuditView> events = auditRepository.findTop50ByOrderByCreatedAtDesc().stream().limit(12)
                .map(value -> new AuditView(value.getId(), value.getUser() == null ? "Система" : value.getUser().getDisplayName(),
                        value.getAction(), value.getDetails(), value.getCreatedAt())).toList();
        return new AdminStatsView(userRepository.count(), spaceRepository.count(), transactionRepository.count(),
                userRepository.countByStatus(UserStatus.LOCKED), roles, events);
    }

    @Transactional(readOnly = true)
    public List<UserView> users() {
        return userRepository.findAll().stream()
                .sorted(Comparator.comparing(User::getCreatedAt))
                .map(this::view).toList();
    }

    @Transactional(readOnly = true)
    public List<AdminSpaceView> spaces() {
        return spaceRepository.findAll().stream()
                .sorted(Comparator.comparing(com.finwise.api.domain.FinanceSpace::getCreatedAt))
                .map(space -> new AdminSpaceView(space.getId(), space.getName(), space.getCurrency(),
                        space.getOwner().getId(), space.getOwner().getDisplayName(), space.getOwner().getEmail(),
                        memberRepository.countBySpaceId(space.getId()), accountRepository.countBySpaceId(space.getId()),
                        transactionRepository.countBySpaceId(space.getId()), accountRepository.totalBalance(space.getId()),
                        space.getCreatedAt()))
                .toList();
    }

    @Transactional
    public UserView lock(UUID userId, boolean locked) {
        User actor = currentUserService.current();
        if (actor.getId().equals(userId)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Нельзя заблокировать собственную учётную запись");
        }
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Пользователь не найден"));
        user.setStatus(locked ? UserStatus.LOCKED : UserStatus.ACTIVE);
        if (locked) user.setTokenVersion(user.getTokenVersion() + 1);
        userRepository.save(user);
        auditService.record(actor, null, locked ? "USER_LOCKED" : "USER_UNLOCKED", user.getEmail());
        return view(user);
    }

    @Transactional
    public UserView updateUser(UUID userId, AdminUserUpdateRequest request) {
        User actor = currentUserService.current();
        if (actor.getId().equals(userId)) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Собственную учётную запись изменяйте через профиль, чтобы не потерять административный доступ");
        }
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Пользователь не найден"));
        String normalizedEmail = request.email().trim().toLowerCase(Locale.ROOT);
        userRepository.findByEmailIgnoreCase(normalizedEmail)
                .filter(existing -> !existing.getId().equals(userId))
                .ifPresent(existing -> { throw new ApiException(HttpStatus.CONFLICT, "Этот email уже используется"); });

        user.setDisplayName(request.displayName().trim());
        user.setEmail(normalizedEmail);
        Role adminRole = roleRepository.findByCode("ROLE_ADMIN")
                .orElseThrow(() -> new ApiException(HttpStatus.INTERNAL_SERVER_ERROR,
                        "Не настроена роль администратора"));
        if (request.administrator()) user.getRoles().add(adminRole);
        else user.getRoles().removeIf(role -> "ROLE_ADMIN".equals(role.getCode()));
        if (request.newPassword() != null && !request.newPassword().isBlank()) {
            user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
            user.setTokenVersion(user.getTokenVersion() + 1);
            log.info("Password reset and existing tokens revoked for user {} by administrator {}", user.getId(), actor.getId());
        }
        userRepository.save(user);
        auditService.record(actor, null, "USER_UPDATED",
                user.getEmail() + "; администратор=" + request.administrator()
                        + (request.newPassword() == null || request.newPassword().isBlank() ? "" : "; пароль сброшен"));
        return view(user);
    }

    private UserView view(User user) {
        String avatar = avatarRepository.findById(user.getId()).map(com.finwise.api.domain.UserAvatar::getAvatarData).orElse(null);
        return new UserView(user.getId(), user.getEmail(), user.getDisplayName(), avatar, user.getStatus(),
                user.getRoles().stream().map(Role::getCode).collect(Collectors.toSet()), user.getCreatedAt());
    }
}

