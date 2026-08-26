package rra.gov.rw.audit.service;

import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class NotificationAccessPolicyTest {

    @Test
    void allowsTheAuthenticatedOwner() {
        assertDoesNotThrow(() -> NotificationAccessPolicy.requireOwner(
                "owner@rra.gov.rw", "OWNER@rra.gov.rw"));
    }

    @Test
    void rejectsCrossUserAccess() {
        assertThrows(AccessDeniedException.class, () -> NotificationAccessPolicy.requireOwner(
                "other@rra.gov.rw", "owner@rra.gov.rw"));
    }

    @Test
    void rejectsMissingAuthenticatedIdentity() {
        assertThrows(AccessDeniedException.class, () -> NotificationAccessPolicy.requireOwner(
                "owner@rra.gov.rw", null));
    }
}
