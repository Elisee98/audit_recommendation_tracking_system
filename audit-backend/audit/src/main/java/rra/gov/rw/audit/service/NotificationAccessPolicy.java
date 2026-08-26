package rra.gov.rw.audit.service;

import org.springframework.security.access.AccessDeniedException;

/** Enforces recipient ownership for notification reads and mutations. */
final class NotificationAccessPolicy {

    private NotificationAccessPolicy() {
    }

    static void requireOwner(String recipientEmail, String authenticatedEmail) {
        if (authenticatedEmail == null
                || recipientEmail == null
                || !recipientEmail.equalsIgnoreCase(authenticatedEmail)) {
            throw new AccessDeniedException("You may only access your own notifications");
        }
    }
}
