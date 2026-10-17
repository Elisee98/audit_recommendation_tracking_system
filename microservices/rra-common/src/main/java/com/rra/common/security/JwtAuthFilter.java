package com.rra.common.security;

import java.io.IOException;
import java.util.ArrayList;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Shared JWT authentication filter for resource services. Previously
 * duplicated across audit/evidence/report/ops/notification services with
 * small per-service extras (department/role header injection, upper-casing).
 * This shared filter is the superset that preserves every behaviour:
 * verifies the token, populates {@code ROLE_<role>} (upper-cased, matching
 * audit-service) and injects {@code X-User-Email}, {@code X-User-Department}
 * and {@code X-User-Role} headers (matching evidence/report controllers).
 *
 * <p>auth-service keeps its own DB-backed {@code JwtAuthFilter} plus its
 * minting {@code JwtUtil} and is NOT migrated to this filter.
 */
@Component
public class JwtAuthFilter extends OncePerRequestFilter {

    private final JwtUtil jwtUtil;

    public JwtAuthFilter(JwtUtil jwtUtil) {
        this.jwtUtil = jwtUtil;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {

        String header = request.getHeader("Authorization");

        if (header != null && header.startsWith("Bearer ")) {
            String token = header.substring(7);

            if (jwtUtil.isValid(token)) {
                String email = jwtUtil.extractEmail(token);
                String role = jwtUtil.extractRole(token);
                String department = jwtUtil.extractDepartment(token);

                var authorities = new ArrayList<SimpleGrantedAuthority>();
                if (role != null && !role.isBlank()) {
                    authorities.add(new SimpleGrantedAuthority("ROLE_" + role.toUpperCase()));
                } else {
                    authorities.add(new SimpleGrantedAuthority("ROLE_USER"));
                }

                UsernamePasswordAuthenticationToken auth =
                        new UsernamePasswordAuthenticationToken(email, null, authorities);
                SecurityContextHolder.getContext().setAuthentication(auth);

                request = new ClaimInjectingRequestWrapper(request, email, department, role);
            }
        }

        filterChain.doFilter(request, response);
    }

    private static class ClaimInjectingRequestWrapper extends jakarta.servlet.http.HttpServletRequestWrapper {
        private final String email;
        private final String department;
        private final String role;

        ClaimInjectingRequestWrapper(HttpServletRequest request, String email, String department, String role) {
            super(request);
            this.email = email;
            this.department = department;
            this.role = role;
        }

        @Override
        public String getHeader(String name) {
            if ("X-User-Email".equalsIgnoreCase(name)) return email;
            if ("X-User-Department".equalsIgnoreCase(name)) return department;
            if ("X-User-Role".equalsIgnoreCase(name)) return role;
            return super.getHeader(name);
        }
    }
}
