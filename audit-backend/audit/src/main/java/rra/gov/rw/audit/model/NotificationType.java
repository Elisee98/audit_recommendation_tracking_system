package rra.gov.rw.audit.model;

/**
 * Stored in {@code notifications.notification_type} as STRING.
 */
public enum NotificationType {
    RECOMMENDATION_UPLOADED,
    RECOMMENDATION_SUBMITTED,
    RECOMMENDATION_UPDATED,
    RECOMMENDATION_VALIDATED,
    WORKFLOW_STATUS_CHANGED,
    STANDALONE_EVIDENCE_SUBMITTED,
    SIGNUP_REQUEST_RECEIVED,
    SIGNUP_REQUEST_DECIDED
}
