package com.rra.auth.exception;

/**
 * Maps to HTTP 404 via the GlobalExceptionHandler.
 */
public class ResourceNotFoundException extends RuntimeException {
    public ResourceNotFoundException(String message) {
        super(message);
    }
}