package com.rra.audit.logging;

import com.rra.common.logging.ApiErrorResponse;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import com.rra.audit.exception.BusinessRuleException;
import com.rra.audit.exception.ResourceNotFoundException;
import jakarta.servlet.http.HttpServletRequest;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import com.fasterxml.jackson.databind.JsonMappingException;

/**
 * Consistent, predictable error handling for the audit service.
 *
 * <p>Every failure is classified into a real HTTP status (400/401/403/404/409/500)
 * instead of collapsing to 500, so the gateway and frontend can react correctly.
 * Responses are always a sanitized {@link ApiErrorResponse}; the full detail is
 * logged against the request correlation id.</p>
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
        String detail = malformedRequestDetail(ex);
        log.warn("Malformed request on {} {}: {}", request.getMethod(), request.getRequestURI(), detail, ex);
        return badRequest("BAD_REQUEST", detail, request);
    }

    private String malformedRequestDetail(Exception ex) {
        if (ex instanceof HttpMessageNotReadableException) {
            Throwable cause = ex.getCause();
            while (cause != null && cause.getCause() != null) cause = cause.getCause();
            if (ex.getCause() instanceof JsonMappingException mapping && !mapping.getPath().isEmpty()) {
                JsonMappingException.Reference field = mapping.getPath().get(mapping.getPath().size() - 1);
                String name = field.getFieldName();
                if (name != null) return "Invalid value for field '" + name + "'. Check its format and try again.";
            }
            if (cause != null && cause != ex) {
                String message = cause.getMessage();
                if (message != null && message.toLowerCase().contains("date")) {
                    return "A date field has an invalid format. Use YYYY-MM-DD.";
                }
            }
            return "Request body is invalid. Check required fields and value formats.";
        }
        return "Malformed or invalid request. Check the request fields and try again.";
    }

    /** Wrong HTTP verb on a known path is a client error (405), never a 500. */
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ApiErrorResponse> handleMethodNotSupported(HttpRequestMethodNotSupportedException ex,
                                                                     HttpServletRequest request) {
        String message = "Method " + request.getMethod() + " is not supported for this endpoint";
        log.warn("Unsupported method on {} {}: {}", request.getMethod(), request.getRequestURI(), message);
        return response(HttpStatus.METHOD_NOT_ALLOWED, "METHOD_NOT_ALLOWED", message, request);
    }

    /** Unsupported Content-Type on an otherwise valid request is 415, never a 500. */
    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ApiErrorResponse> handleMediaTypeNotSupported(HttpMediaTypeNotSupportedException ex,
                                                                          HttpServletRequest request) {
        String message = "Content type " + ex.getContentType() + " is not supported by this endpoint";
        log.warn("Unsupported content type on {} {}: {}", request.getMethod(), request.getRequestURI(), message);
        return response(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "UNSUPPORTED_MEDIA_TYPE", message, request);
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ApiErrorResponse> handleAccessDenied(AccessDeniedException ex,
                                                               HttpServletRequest request) {
        return forbidden(ex.getMessage(), request);
    }

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ApiErrorResponse> handleAuthentication(AuthenticationException ex,
                                                                 HttpServletRequest request) {
        return response(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED",
                "Authentication is required to perform this action", request);
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ApiErrorResponse> handleNoResource(NoResourceFoundException ex,
                                                             HttpServletRequest request) {
        return response(HttpStatus.NOT_FOUND, "NOT_FOUND",
                "The requested resource was not found", request);
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ApiErrorResponse> handleResourceNotFound(ResourceNotFoundException ex,
                                                                   HttpServletRequest request) {
        return response(HttpStatus.NOT_FOUND, "NOT_FOUND", ex.getMessage(), request);
    }

    @ExceptionHandler(RuntimeException.class)
    public ResponseEntity<ApiErrorResponse> handleRuntime(RuntimeException ex,
                                                          HttpServletRequest request) {
        String message = ex.getMessage() == null ? "Request could not be processed" : ex.getMessage();
        // The other agent's workflow code throws plain RuntimeExceptions for
        // validation failures (e.g. type-guard, dispatch guards) — those are
        // client errors, never 500s. Classify before falling through.
        if (isPermissionDenied(message)) {
            return forbidden(message, request);
        }
        if (isNotFound(message)) {
            log.warn("Resource not found on {} {}: {}", request.getMethod(), request.getRequestURI(), message);
            return response(HttpStatus.NOT_FOUND, "NOT_FOUND", message, request);
        }
        if (isConflict(message)) {
            return response(HttpStatus.CONFLICT, "CONFLICT", message, request);
        }
        if (isBadInput(ex, message)) {
            return badRequest("BAD_REQUEST", message, request);
        }
        // Unknown runtime failure: log with stack trace and report honestly.
        // Mislabelling a genuine server fault as 400 would hide real bugs.
        log.error("Unhandled runtime exception on {} {}: {}",
                request.getMethod(), request.getRequestURI(), message, ex);
        return response(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_ERROR",
                "An unexpected error occurred. Please try again.", request);
    }

    @ExceptionHandler(BusinessRuleException.class)
    public ResponseEntity<ApiErrorResponse> handleBusinessRule(BusinessRuleException ex,
                                                               HttpServletRequest request) {
        String message = ex.getMessage() == null ? "Request could not be processed" : ex.getMessage();
        if (isPermissionDenied(message)) {
            return forbidden(message, request);
        }
        return badRequest("BAD_REQUEST", message, request);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiErrorResponse> handleException(Exception ex, HttpServletRequest request) {
        String message = ex.getMessage() == null ? "Unknown error" : ex.getMessage();

        if (isPermissionDenied(message)) {
            return forbidden(message, request);
        }
        if (isNotFound(message)) {
            log.warn("Resource not found on {} {}: {}", request.getMethod(), request.getRequestURI(), message);
            return response(HttpStatus.NOT_FOUND, "NOT_FOUND", message, request);
        }
        if (isConflict(message)) {
            return response(HttpStatus.CONFLICT, "CONFLICT", message, request);
        }
        if (isBadInput(ex, message)) {
            return badRequest("BAD_REQUEST", message, request);
        }

        log.error("Unhandled exception on {} {}: {}", request.getMethod(), request.getRequestURI(), message, ex);
        return response(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_ERROR",
                "An unexpected error occurred. Please try again.", request);
    }

    private ResponseEntity<ApiErrorResponse> forbidden(String message, HttpServletRequest request) {
        String finalMessage = (message == null || message.isBlank())
                ? "You do not have permission to perform this action" : message;
        return response(HttpStatus.FORBIDDEN, "FORBIDDEN", finalMessage, request);
    }

    /** Authorization failures surfaced as plain messages instead of {@link AccessDeniedException}. */
    private boolean isPermissionDenied(String message) {
        return containsIgnoreCase(message, "do not have permission")
                || containsIgnoreCase(message, "access denied")
                || containsIgnoreCase(message, "not authorized")
                || containsIgnoreCase(message, "not authorised")
                || containsIgnoreCase(message, "administrator role required")
                || containsIgnoreCase(message, "auditor access required")
                || containsIgnoreCase(message, "only admin")
                || containsIgnoreCase(message, "only directors")
                || containsIgnoreCase(message, "only the responsible")
                || containsIgnoreCase(message, "can only create")
                || containsIgnoreCase(message, "permission to");
    }

    private boolean isNotFound(String message) {
        return containsIgnoreCase(message, "not found")
                || containsIgnoreCase(message, "does not exist")
                || containsIgnoreCase(message, "no such");
    }

    private boolean isConflict(String message) {
        return containsIgnoreCase(message, "already exists")
                || containsIgnoreCase(message, "duplicate");
    }

    /** Client-side mistakes (bad argument, illegal state, malformed value) — never a server fault. */
    private boolean isBadInput(Exception ex, String message) {
        return ex instanceof IllegalArgumentException
                || ex instanceof IllegalStateException
                || containsIgnoreCase(message, "is required")
                || containsIgnoreCase(message, "must be")
                || containsIgnoreCase(message, "not allowed")
                || containsIgnoreCase(message, "invalid")
                || containsIgnoreCase(message, "value too long")
                || containsIgnoreCase(message, "violates check constraint");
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
