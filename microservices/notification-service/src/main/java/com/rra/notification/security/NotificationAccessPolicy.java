package com.rra.notification.security;

import java.util.Set;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/**
 * Authorization policy for notification endpoints. Ownership of notifications
 * is enforced per-recipient; a small set of endpoints (mail self-test) is
 * ADMIN-only. Denials surface as 403 via AccessDeniedException.
 */
@Component
public class NotificationAccessPolicy {

    private static final String ADMIN_ROLE = "ROLE_ADMIN";

    public boolean isAdmin() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return authentication != null && authentication.getAuthorities().stream()
                .anyMatch(authority -> ADMIN_ROLE.equals(authority.getAuthority()));
    }

    public void requireAdmin() {
        if (!isAdmin()) {
            throw new AccessDeniedException("Administrator role required");
        }
    }

    /** A user may only read/acknowledge/delete their own notifications. */
    public void requireOwnNotifications(String recipientEmail, String authenticatedEmail) {
        if (authenticatedEmail == null || recipientEmail == null
                || !recipientEmail.equalsIgnoreCase(authenticatedEmail)) {
            throw new AccessDeniedException("You may only access your own notifications");
        }
    }
}