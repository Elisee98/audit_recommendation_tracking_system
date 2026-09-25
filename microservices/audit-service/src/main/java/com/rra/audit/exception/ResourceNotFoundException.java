package com.rra.audit.exception;

/** A requested resource does not exist (HTTP 404). Ported from the monolith. */
public class ResourceNotFoundException extends RuntimeException {

    public ResourceNotFoundException(String message) {
        super(message);
    }

    public ResourceNotFoundException(String message, Throwable cause) {
        super(message, cause);
    }
}