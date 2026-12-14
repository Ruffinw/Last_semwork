package com.finwise.api.service;

import com.finwise.api.repository.RoleRepository;
import com.finwise.api.repository.SpaceMemberRepository;
import com.finwise.api.repository.UserAvatarRepository;
import com.finwise.api.repository.UserRepository;
import com.finwise.api.security.JwtService;
import com.finwise.api.web.ApiDtos.RegisterRequest;
import com.finwise.api.web.ApiException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class AuthMissingRoleTest {
    @Test
    void missingOwnerRoleHasUsefulDiagnosticAndDoesNotCreateSpace() {
        var users = mock(UserRepository.class);
        var roles = mock(RoleRepository.class);
        var spaces = mock(SpaceService.class);
        when(roles.findByCode("ROLE_OWNER")).thenReturn(Optional.empty());
        var service = new AuthService(users, mock(UserAvatarRepository.class), roles, mock(SpaceMemberRepository.class),
                mock(PasswordEncoder.class), mock(JwtService.class), spaces,
                mock(CurrentUserService.class), mock(AuditService.class));
        var error = catchThrowableOfType(() -> service.register(new RegisterRequest("Пользователь", "new@example.com", "Password123")), ApiException.class);
        assertThat(error).isNotNull();
        assertThat(error.getStatus()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(error.getMessage()).contains("роль владельца");
        verifyNoInteractions(spaces);
    }
}
