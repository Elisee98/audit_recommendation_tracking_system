package com.rra.auth.logging;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import jakarta.servlet.http.HttpServletRequest;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;

/**
 * Consistent error handling for every service.
 *
 * <p>Clients always receive a sanitized {@link ApiErrorResponse} (no stack traces, no
 * database or infrastructure detail). Full exception detail goes to the structured
 * log where it is linked to the request by correlationId.</p>
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiErrorResponse> handleValidation(MethodArgumentNotValidException ex,
                                                             HttpServletRequest request) {
        List<String> errors = new ArrayList<>();
        for (FieldError fe : ex.getBindingResult().getFieldErrors()) {
            errors.add(fe.getField() + ": " + fe.getDefaultMessage());
        }
        String message = errors.isEmpty() ? "Validation failed" : String.join("; ", errors);
        log.warn("Validation failed on {} {}: {}", request.getMethod(), request.getRequestURI(), message);
        return badRequest("VALIDATION_FAILED", message, request);
    }

    @ExceptionHandler({HttpMessageNotReadableException.class,
            MethodArgumentTypeMismatchException.class,
            MissingServletRequestParameterException.class,
            MissingServletRequestPartException.class,
            MaxUploadSizeExceededException.class})
    public ResponseEntity<ApiErrorResponse> handleMalformed(Exception ex, HttpServletRequest request) {
        return badRequest("BAD_REQUEST", "Malformed or invalid request", request);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiErrorResponse> handleException(Exception ex, HttpServletRequest request) {
        String message = ex.getMessage() == null ? "Unknown error" : ex.getMessage();

        if (containsIgnoreCase(message, "not found") || containsIgnoreCase(message, "does not exist")) {
            log.warn("Resource not found on {} {}: {}", request.getMethod(), request.getRequestURI(), message);
            return response(HttpStatus.NOT_FOUND, "NOT_FOUND", message, request);
        }
        if (containsIgnoreCase(message, "Invalid email or password")) {
            log.warn("Bad login attempt on {} {}: {}", request.getMethod(), request.getRequestURI(), message);
            return response(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", message, request);
        }
        if (containsIgnoreCase(message, "has been deactivated")) {
            return response(HttpStatus.FORBIDDEN, "ACCOUNT_DEACTIVATED", message, request);
        }
        if (containsIgnoreCase(message, "invalid or expired verification code")) {
            return response(HttpStatus.BAD_REQUEST, "INVALID_OTP", message, request);
        }
        if (containsIgnoreCase(message, "could not send the verification code email")
                || containsIgnoreCase(message, "unable to deliver the temporary password email")
                || containsIgnoreCase(message, "passwords do not match")) {
            return badRequest("BAD_REQUEST", message, request);
        }
        if (containsIgnoreCase(message, "already registered") || containsIgnoreCase(message, "already exists")) {
            return response(HttpStatus.CONFLICT, "CONFLICT", message, request);
        }
        if (ex instanceof IllegalArgumentException) {
            return badRequest("BAD_REQUEST", message, request);
        }

        log.error("Unhandled exception on {} {}: {}", request.getMethod(), request.getRequestURI(), message, ex);
        return response(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_ERROR",
                "An unexpected error occurred. Please try again.", request);
    }

    private ResponseEntity<ApiErrorResponse> badRequest(String errorCode, String message, HttpServletRequest request) {
        return response(HttpStatus.BAD_REQUEST, errorCode, message, request);
    }

    private ResponseEntity<ApiErrorResponse> response(HttpStatus status, String errorCode,
                                                      String message, HttpServletRequest request) {
        ApiErrorResponse body = new ApiErrorResponse();
        body.setTimestamp(Instant.now().toString());
        body.setStatus(status.value());
        body.setError(status.getReasonPhrase());
        body.setErrorCode(errorCode);
        body.setMessage(message);
        body.setPath(request.getRequestURI());
        body.setCorrelationId(MDC.get("correlationId"));
        return ResponseEntity.status(status).body(body);
    }

    private boolean containsIgnoreCase(String text, String fragment) {
        return text != null && text.toLowerCase().contains(fragment.toLowerCase());
    }
}