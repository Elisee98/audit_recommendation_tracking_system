package com.rra.audit.exception;

/** A business-rule violation (HTTP 400). Ported from the monolith. */
public class BusinessRuleException extends RuntimeException {

    public BusinessRuleException(String message) {
        super(message);
    }

    public BusinessRuleException(String message, Throwable cause) {
        super(message, cause);
    }
}