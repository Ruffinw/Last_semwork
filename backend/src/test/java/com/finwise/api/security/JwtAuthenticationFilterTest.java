package com.finwise.api.security;

import com.finwise.api.domain.User;
import com.finwise.api.repository.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class JwtAuthenticationFilterTest {
    private final JwtService jwt = new JwtService("ZmluYW5jZS1mbG93LWludGVsbGlnZW5jZS1zZWNyZXQtMjAyNg==", 30);

    @AfterEach void clearContext() { SecurityContextHolder.clearContext(); }

    @Test
    void rejectsTokenAfterPasswordVersionChanges() throws Exception {
        User user = new User();
        user.setEmail("owner@example.com");
        String oldToken = jwt.issue(user);
        user.setTokenVersion(1);
        String newToken = jwt.issue(user);
        UserRepository users = mock(UserRepository.class);
        when(users.findByEmailIgnoreCase(user.getEmail())).thenReturn(Optional.of(user));
        var filter = new JwtAuthenticationFilter(jwt, users);

        assertThat(authenticates(filter, oldToken)).isFalse();
        assertThat(authenticates(filter, newToken)).isTrue();
    }

    private boolean authenticates(JwtAuthenticationFilter filter, String token) throws Exception {
        SecurityContextHolder.clearContext();
        var request = new MockHttpServletRequest("GET", "/api/auth/me");
        request.addHeader("Authorization", "Bearer " + token);
        var authenticated = new boolean[1];
        filter.doFilter(request, new MockHttpServletResponse(), (req, res) ->
                authenticated[0] = SecurityContextHolder.getContext().getAuthentication() != null);
        return authenticated[0];
    }
}
