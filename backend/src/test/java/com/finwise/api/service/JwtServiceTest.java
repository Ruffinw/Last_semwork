package com.finwise.api.service;

import com.finwise.api.domain.Role;
import com.finwise.api.domain.User;
import com.finwise.api.security.JwtService;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashSet;

import static org.assertj.core.api.Assertions.assertThat;

class JwtServiceTest {
    @Test
    void issuedTokenKeepsUserIdentity() {
        JwtService service = new JwtService("ZmluYW5jZS1mbG93LWludGVsbGlnZW5jZS1zZWNyZXQtMjAyNg==", 30);
        Role role = new Role();
        role.setCode("ROLE_OWNER");
        User user = new User();
        user.setEmail("owner@example.com");
        user.setRoles(new LinkedHashSet<>());
        user.getRoles().add(role);

        String token = service.issue(user);

        assertThat(service.subject(token)).isEqualTo("owner@example.com");
    }
}

