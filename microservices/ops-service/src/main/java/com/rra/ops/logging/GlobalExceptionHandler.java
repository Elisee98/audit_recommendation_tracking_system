package com.rra.ops.logging;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import com.rra.ops.exception.BusinessRuleException;
import com.rra.ops.exception.ResourceNotFoundException;
import jakarta.servlet.http.HttpServletRequest;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;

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

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ApiErrorResponse> handleAccessDenied(AccessDeniedException ex,
                                                               HttpServletRequest request) {
        return response(HttpStatus.FORBIDDEN, "FORBIDDEN",
                ex.getMessage() != null ? ex.getMessage() : "Access denied", request);
    }

    @ExceptionHandler(BusinessRuleException.class)
    public ResponseEntity<ApiErrorResponse> handleBusinessRule(BusinessRuleException ex,
                                                               HttpServletRequest request) {
        log.warn("Business rule violation on {} {}: {}", request.getMethod(), request.getRequestURI(), ex.getMessage());
        return badRequest("BAD_REQUEST", ex.getMessage(), request);
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ApiErrorResponse> handleResourceNotFound(ResourceNotFoundException ex,
                                                                   HttpServletRequest request) {
        return response(HttpStatus.NOT_FOUND, "NOT_FOUND", ex.getMessage(), request);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiErrorResponse> handleException(Exception ex, HttpServletRequest request) {
        String message = ex.getMessage() == null ? "Unknown error" : ex.getMessage();

        if (containsIgnoreCase(message, "not found") || containsIgnoreCase(message, "does not exist")) {
            log.warn("Resource not found on {} {}: {}", request.getMethod(), request.getRequestURI(), message);
            return response(HttpStatus.NOT_FOUND, "NOT_FOUND", message, request);
        }
        if (containsIgnoreCase(message, "already exists") || containsIgnoreCase(message, "duplicate")) {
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