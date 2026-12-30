package com.rra.report.exception;

/**
 * Audit-service is unreachable or returned an unusable response.
 * Maps to HTTP 502 via the GlobalExceptionHandler so the frontend can
 * tell "no data because the source is down" apart from "genuinely zero
 * recommendations" — never collapse this into an empty list.
 */
public class AuditServiceUnavailableException extends RuntimeException {

    public AuditServiceUnavailableException(String message) {
        super(message);
    }

    public AuditServiceUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
