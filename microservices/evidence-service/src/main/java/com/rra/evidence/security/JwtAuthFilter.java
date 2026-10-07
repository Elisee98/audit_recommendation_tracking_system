package com.rra.evidence.security;

import java.io.IOException;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
public class JwtAuthFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(JwtAuthFilter.class);

    private final JwtUtil jwtUtil;

    public JwtAuthFilter(JwtUtil jwtUtil) {
        this.jwtUtil = jwtUtil;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {

        String header = request.getHeader("Authorization");

        log.debug("JwtAuthFilter [{} {}] authHeader={} hasValidToken={}",
                request.getMethod(), request.getRequestURI(),
                header != null && header.startsWith("Bearer ") ? "PRESENT" : "MISSING",
                header != null && header.startsWith("Bearer ")
                        ? jwtUtil.isValid(header.substring(7))
                        : false);

        if (header != null && header.startsWith("Bearer ")) {
            String token = header.substring(7);
            if (jwtUtil.isValid(token)) {
                String email = jwtUtil.extractEmail(token);
                String role = jwtUtil.extractRole(token);
                String department = jwtUtil.extractDepartment(token);
                UsernamePasswordAuthenticationToken auth =
                        new UsernamePasswordAuthenticationToken(
                                email, null,
                                java.util.Collections.singleton(
                                        new org.springframework.security.core.authority.SimpleGrantedAuthority(
                                                role != null ? "ROLE_" + role : "ROLE_USER")));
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
