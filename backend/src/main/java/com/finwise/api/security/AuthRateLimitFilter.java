package com.finwise.api.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;

/** Лимиты хранятся в памяти */
@Slf4j
public class AuthRateLimitFilter extends OncePerRequestFilter {
    private static final int MAX_CLIENTS = 10_000;
    private final Map<String, Window> windows = new HashMap<>();
    private final Clock clock;

    public AuthRateLimitFilter() { this(Clock.systemUTC()); }
    AuthRateLimitFilter(Clock clock) { this.clock = clock; }

    private record Window(long expiresAt, int count) {}

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String path = request.getServletPath();
        if (!"POST".equals(request.getMethod()) || (!"/api/auth/login".equals(path) && !"/api/auth/register".equals(path))) {
            chain.doFilter(request, response);
            return;
        }
        boolean login = path.endsWith("/login");
        int limit = login ? 10 : 5;
        long period = (login ? Duration.ofMinutes(5) : Duration.ofHours(1)).toMillis();
        long now = clock.millis();
        // Берём адрес соединения, а не заголовок, который может подменить клиент.
        String key = path + ':' + request.getRemoteAddr();
        long retryAfter;
        synchronized (windows) {
            windows.entrySet().removeIf(entry -> entry.getValue().expiresAt() <= now);
            Window current = windows.get(key);
            if (current == null && windows.size() >= MAX_CLIENTS) {
                retryAfter = 60;
            } else if (current == null) {
                windows.put(key, new Window(now + period, 1));
                retryAfter = 0;
            } else if (current.count() >= limit) {
                retryAfter = Math.max(1, (current.expiresAt() - now + 999) / 1000);
            } else {
                windows.put(key, new Window(current.expiresAt(), current.count() + 1));
                retryAfter = 0;
            }
        }
        if (retryAfter != 0) {
            log.warn("Authentication rate limit exceeded for {}", path);
            response.setStatus(429);
            response.setHeader("Retry-After", Long.toString(retryAfter));
            response.setContentType("application/problem+json");
            response.setCharacterEncoding("UTF-8");
            response.getWriter().write("{\"status\":429,\"detail\":\"Слишком много попыток. Повторите позже.\"}");
            return;
        }
        chain.doFilter(request, response);
    }
}
