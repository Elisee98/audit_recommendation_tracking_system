package rra.gov.rw.audit.exception;

/**
 * Thrown when a business rule or validation constraint is violated.
 * Maps to HTTP 400 (Bad Request).
 */
public class BusinessRuleException extends RuntimeException {

    public BusinessRuleException(String message) {
        super(message);
    }

    public BusinessRuleException(String message, Throwable cause) {
        super(message, cause);
    }
}
