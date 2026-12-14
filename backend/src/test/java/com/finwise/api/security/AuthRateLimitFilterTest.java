package com.finwise.api.security;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

class AuthRateLimitFilterTest {
    @Test
    void limitsLoginAndRegistrationSeparatelyPerClientAndReturnsRetryAfter() throws Exception {
        var filter = new AuthRateLimitFilter(Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC));
        for (int i = 0; i < 10; i++) assertThat(request(filter, "/api/auth/login", "192.0.2.1").getStatus()).isEqualTo(200);
        var limitedLogin = request(filter, "/api/auth/login", "192.0.2.1");
        assertThat(limitedLogin.getStatus()).isEqualTo(429);
        assertThat(limitedLogin.getHeader("Retry-After")).isEqualTo("300");
        assertThat(request(filter, "/api/auth/login", "192.0.2.2").getStatus()).isEqualTo(200);
        for (int i = 0; i < 5; i++) assertThat(request(filter, "/api/auth/register", "192.0.2.1").getStatus()).isEqualTo(200);
        assertThat(request(filter, "/api/auth/register", "192.0.2.1").getStatus()).isEqualTo(429);
    }

    private MockHttpServletResponse request(AuthRateLimitFilter filter, String path, String address) throws Exception {
        var request = new MockHttpServletRequest("POST", path);
        request.setServletPath(path);
        request.setRemoteAddr(address);
        var response = new MockHttpServletResponse();
        filter.doFilter(request, response, new MockFilterChain());
        return response;
    }
}
