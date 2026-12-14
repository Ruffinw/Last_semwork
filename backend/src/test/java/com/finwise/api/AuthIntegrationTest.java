package com.finwise.api;

import com.finwise.api.domain.Role;
import com.finwise.api.repository.CategoryRepository;
import com.finwise.api.repository.RoleRepository;
import com.finwise.api.repository.SpaceMemberRepository;
import com.finwise.api.repository.UserRepository;
import com.finwise.api.service.AuthService;
import com.finwise.api.service.PlanningService;
import com.finwise.api.security.JwtService;
import com.finwise.api.repository.UserAvatarRepository;
import com.finwise.api.domain.DomainEnums.TransactionType;
import com.finwise.api.web.ApiDtos.RegisterRequest;
import com.finwise.api.web.ApiDtos.LoginRequest;
import com.finwise.api.web.ApiDtos.ProfileUpdateRequest;
import com.finwise.api.web.ApiDtos.PasswordChangeRequest;
import com.finwise.api.web.ApiDtos.AvatarUpdateRequest;
import com.finwise.api.web.ApiDtos.CategoryRequest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class AuthIntegrationTest {
    @Autowired AuthService authService;
    @Autowired RoleRepository roleRepository;
    @Autowired UserRepository userRepository;
    @Autowired SpaceMemberRepository memberRepository;
    @Autowired CategoryRepository categoryRepository;
    @Autowired PlanningService planningService;
    @Autowired JwtService jwtService;
    @Autowired UserAvatarRepository avatarRepository;

    @BeforeEach
    void setUpRoles() {
        if (roleRepository.findByCode("ROLE_OWNER").isEmpty()) {
            Role role = new Role();
            role.setCode("ROLE_OWNER");
            role.setTitle("Владелец");
            roleRepository.save(role);
        }
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void registrationCreatesUserSpaceMembershipAndDomainCategories() {
        var response = authService.register(new RegisterRequest("Новый пользователь", "new@example.com", "StrongPass1!"));

        assertThat(response.accessToken()).isNotBlank();
        assertThat(userRepository.findByEmailIgnoreCase("new@example.com")).isPresent();
        assertThat(memberRepository.findByUserEmailIgnoreCaseOrderByJoinedAtAsc("new@example.com")).hasSize(1);
        assertThat(categoryRepository.findBySpaceIdOrderByTypeAscNameAsc(response.defaultSpaceId())).hasSizeGreaterThanOrEqualTo(10);
    }

    @Test
    void userCanUpdateNamePasswordAndAvatar() {
        var registration = authService.register(new RegisterRequest("Новый пользователь", "profile@example.com", "StrongPass1!"));
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("profile@example.com", "", java.util.List.of()));

        var profile = authService.updateProfile(new ProfileUpdateRequest("Обновлённое имя"));
        authService.changePassword(new PasswordChangeRequest("StrongPass1!", "NewStrongPass2!"));
        var withAvatar = authService.updateAvatar(new AvatarUpdateRequest("data:image/png;base64,aGVsbG8="));

        assertThat(profile.displayName()).isEqualTo("Обновлённое имя");
        assertThat(withAvatar.avatarData()).startsWith("data:image/png;base64,");
        var user = userRepository.findByEmailIgnoreCase("profile@example.com").orElseThrow();
        assertThat(avatarRepository.findById(user.getId())).isPresent();
        assertThat(jwtService.matchesUser(registration.accessToken(), user)).isFalse();
        var newToken = authService.login(new LoginRequest("profile@example.com", "NewStrongPass2!")).accessToken();
        assertThat(jwtService.matchesUser(newToken, user)).isTrue();
        authService.updateAvatar(new AvatarUpdateRequest(null));
        assertThat(avatarRepository.findById(user.getId())).isEmpty();
    }

    @Test
    void userCanCreatePersonalCategoryInOwnSpace() {
        var registration = authService.register(new RegisterRequest("Категории", "categories@example.com", "StrongPass1!"));
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("categories@example.com", "", java.util.List.of()));

        var category = planningService.createCategory(registration.defaultSpaceId(),
                new CategoryRequest("Питомцы", TransactionType.EXPENSE, "#5A8F7B"));

        assertThat(category.name()).isEqualTo("Питомцы");
        assertThat(category.type()).isEqualTo(TransactionType.EXPENSE);
        assertThat(category.system()).isFalse();
        assertThat(planningService.categories(registration.defaultSpaceId()))
                .anyMatch(item -> item.id().equals(category.id()));
    }
}

