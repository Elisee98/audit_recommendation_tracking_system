package com.rra.auth.security;

import java.io.IOException;
import java.util.List;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import com.rra.auth.model.User;
import com.rra.auth.repository.UserRepository;

/**
 * Authenticates requests carrying a valid {@code Authorization: Bearer} JWT.
 *
 * <p>On success the security context is populated with the token subject
 * (email) and a single {@code ROLE_<role>} authority derived from the token
 * claim. Requests without a token (or with an invalid one) simply continue
 * unauthenticated and are later handled by the authorization rules.</p>
 */
@Component
public class JwtAuthFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(JwtAuthFilter.class);

    private final JwtUtil jwtUtil;
    private final UserRepository userRepository;

    public JwtAuthFilter(JwtUtil jwtUtil, UserRepository userRepository) {
        this.jwtUtil = jwtUtil;
        this.userRepository = userRepository;
    }

    @Override
    protected boolean shouldNotFilterErrorDispatch() {
        return true;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith("Bearer ")) {
            String token = header.substring(7);
            String subject = null;
            try {
                if (jwtUtil.isValid(token)) {
                    subject = jwtUtil.extractEmail(token);
                }
            } catch (Exception e) {
                log.warn("Invalid JWT on {} {}: {}", request.getMethod(), request.getRequestURI(), e.getMessage());
            }

            final String email = subject;
            if (email != null && SecurityContextHolder.getContext().getAuthentication() == null) {
                userRepository.findByEmailIgnoreCase(email)
                        .or(() -> userRepository.findByEmail(email))
                        .filter(user -> !Boolean.TRUE.equals(user.getIsDeleted()))
                        .ifPresent(user -> {
                            var authorities = List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole().name()));
                            UsernamePasswordAuthenticationToken authentication =
                                    new UsernamePasswordAuthenticationToken(user.getEmail(), null, authorities);
                            authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                            SecurityContextHolder.getContext().setAuthentication(authentication);
                            log.debug("Authenticated {} as {}", user.getEmail(), user.getRole());
                        });
            }
        }

        filterChain.doFilter(request, response);
    }
}