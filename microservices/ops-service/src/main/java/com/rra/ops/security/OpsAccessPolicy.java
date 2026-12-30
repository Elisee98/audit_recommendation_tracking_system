package com.rra.ops.security;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/**
 * Authorization guard for operational endpoints.
 *
 * <p>The JWT filter populates {@code ROLE_ADMIN} on the principal; this guard
 * centralizes the ADMIN-only rule so controllers stay free of security wiring.
 * Mirrors the monolith {@code PermissionUtil.canManageBackups}. Safe to promote
 * to a shared library when other services adopt the same pattern.
 */
@Component
public class OpsAccessPolicy {

    private static final String ADMIN_AUTHORITY = "ROLE_ADMIN";

    public void requireAdmin() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        boolean admin = authentication != null && authentication.getAuthorities().stream()
                .anyMatch(authority -> ADMIN_AUTHORITY.equals(authority.getAuthority()));
        if (!admin) {
            throw new AccessDeniedException("Only ADMIN can manage backups");
        }
    }
}