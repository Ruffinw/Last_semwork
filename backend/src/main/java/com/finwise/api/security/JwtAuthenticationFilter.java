package com.finwise.api.security;

import com.finwise.api.domain.DomainEnums.UserStatus;
import com.finwise.api.repository.UserRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

@Component
@RequiredArgsConstructor
@Slf4j
public class JwtAuthenticationFilter extends OncePerRequestFilter {
    private final JwtService jwtService;
    private final UserRepository userRepository;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith("Bearer ") && SecurityContextHolder.getContext().getAuthentication() == null) {
            try {
                String token = header.substring(7);
                String email = jwtService.subject(token);
                userRepository.findByEmailIgnoreCase(email)
                        .filter(user -> user.getStatus() == UserStatus.ACTIVE)
                        .filter(user -> jwtService.matchesUser(token, user))
                        .ifPresent(user -> {
                            var authorities = user.getRoles().stream()
                                    .map(role -> new SimpleGrantedAuthority(role.getCode()))
                                    .toList();
                            var authentication = new UsernamePasswordAuthenticationToken(user.getEmail(), null, authorities);
                            SecurityContextHolder.getContext().setAuthentication(authentication);
                        });
            } catch (RuntimeException exception) {
                log.warn("JWT authentication could not load the current user: {}", exception.toString());
                SecurityContextHolder.clearContext();
            }
        }
        filterChain.doFilter(request, response);
    }
}

