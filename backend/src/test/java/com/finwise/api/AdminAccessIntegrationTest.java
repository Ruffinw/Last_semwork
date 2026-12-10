package com.finwise.api;

import com.finwise.api.domain.Role;
import com.finwise.api.domain.User;
import com.finwise.api.domain.DomainEnums.AccountType;
import com.finwise.api.domain.DomainEnums.SpacePermission;
import com.finwise.api.repository.RoleRepository;
import com.finwise.api.repository.UserRepository;
import com.finwise.api.service.AccountService;
import com.finwise.api.service.AdminService;
import com.finwise.api.service.SpaceService;
import com.finwise.api.web.ApiDtos.AccountRequest;
import com.finwise.api.web.ApiDtos.AdminUserUpdateRequest;
import com.finwise.api.web.ApiDtos.MemberInviteRequest;
import com.finwise.api.web.ApiDtos.MemberPermissionRequest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.LinkedHashSet;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class AdminAccessIntegrationTest {
    @Autowired RoleRepository roleRepository;
    @Autowired UserRepository userRepository;
    @Autowired SpaceService spaceService;
    @Autowired AccountService accountService;
    @Autowired AdminService adminService;

    private User admin;
    private User owner;
    private User member;

    @BeforeEach
    void setUp() {
        Role adminRole = role("ROLE_ADMIN", "Администратор");
        Role ownerRole = role("ROLE_OWNER", "Владелец");
        role("ROLE_MEMBER", "Участник");
        admin = user("admin-test@finwise.local", "Тестовый администратор", adminRole);
        owner = user("owner-test@finwise.local", "Владелец", ownerRole);
        member = user("member-test@finwise.local", "Участник", ownerRole);
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                admin.getEmail(), "", java.util.List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))));
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void administratorCanOpenAndChangeAnySpaceWithoutMembership() {
        var space = spaceService.createOwned(owner, "Чужое пространство", "BYN");

        var listed = spaceService.list();
        var account = accountService.create(space.getId(),
                new AccountRequest("Административный счёт", AccountType.BANK, "BYN", new BigDecimal("100.00")));

        assertThat(listed).singleElement().satisfies(view -> {
            assertThat(view.id()).isEqualTo(space.getId());
            assertThat(view.administrativeAccess()).isTrue();
            assertThat(view.permission()).isEqualTo(SpacePermission.OWNER);
        });
        assertThat(account.balance()).isEqualByComparingTo("100.00");
    }

    @Test
    void administratorCanEditUsersAndManageSpaceMembers() {
        var space = spaceService.createOwned(owner, "Семейный бюджет", "BYN");
        spaceService.invite(space.getId(), new MemberInviteRequest(member.getEmail(), SpacePermission.VIEWER));
        var changedMember = spaceService.updateMember(space.getId(), member.getId(),
                new MemberPermissionRequest(SpacePermission.EDITOR));
        var changedUser = adminService.updateUser(member.getId(),
                new AdminUserUpdateRequest("Новый участник", "updated-member@finwise.local", true, "ChangedPass1!"));

        assertThat(changedMember.permission()).isEqualTo(SpacePermission.EDITOR);
        assertThat(changedUser.email()).isEqualTo("updated-member@finwise.local");
        assertThat(changedUser.roles()).contains("ROLE_ADMIN");

        spaceService.removeMember(space.getId(), member.getId());
        assertThat(spaceService.members(space.getId())).extracting(value -> value.userId()).doesNotContain(member.getId());
    }

    private Role role(String code, String title) {
        return roleRepository.findByCode(code).orElseGet(() -> {
            Role value = new Role();
            value.setCode(code);
            value.setTitle(title);
            return roleRepository.save(value);
        });
    }

    private User user(String email, String displayName, Role role) {
        User value = new User();
        value.setEmail(email);
        value.setDisplayName(displayName);
        value.setPasswordHash("not-used-in-service-test");
        value.setRoles(new LinkedHashSet<>());
        value.getRoles().add(role);
        return userRepository.save(value);
    }
}
