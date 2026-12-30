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
        String message = malformedRequestDetail(ex);
        log.warn("Malformed request on {} {}: {}", request.getMethod(), request.getRequestURI(), message, ex);
        return badRequest("BAD_REQUEST", message, request);
    }

    private String malformedRequestDetail(Exception ex) {
        if (ex instanceof HttpMessageNotReadableException) {
            JsonMappingException mapping = findCause(ex, JsonMappingException.class);
            if (mapping != null && !mapping.getPath().isEmpty()) {
                JsonMappingException.Reference field = mapping.getPath().get(mapping.getPath().size() - 1);
                if (field.getFieldName() != null) {
                    return "Invalid value for field '" + field.getFieldName() + "'. Check its format and try again.";
                }
            }
            Throwable root = rootCause(ex);
            if (root != ex && root.getMessage() != null
                    && root.getMessage().toLowerCase().contains("date")) {
                return "A date field has an invalid format. Use YYYY-MM-DD.";
            }
            return "Request body is invalid. Check required fields and value formats.";
        }
        if (ex instanceof MethodArgumentTypeMismatchException mismatch) {
            return "Invalid value for parameter '" + mismatch.getName() + "'.";
        }
        if (ex instanceof MissingServletRequestParameterException missing) {
            return "Required parameter '" + missing.getParameterName() + "' is missing.";
        }
        if (ex instanceof MissingServletRequestPartException missing) {
            return "Required request part '" + missing.getRequestPartName() + "' is missing.";
        }
        if (ex instanceof MaxUploadSizeExceededException) {
            return "The uploaded file exceeds the allowed size.";
        }
        return "Malformed or invalid request. Check the request fields and try again.";
    }

    private <T extends Throwable> T findCause(Throwable ex, Class<T> type) {
        Throwable current = ex;
        while (current != null) {
            if (type.isInstance(current)) return type.cast(current);
            current = current.getCause();
        }
        return null;
    }

    private Throwable rootCause(Throwable ex) {
        Throwable current = ex;
        while (current.getCause() != null && current.getCause() != current) current = current.getCause();
        return current;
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
        if (containsIgnoreCase(message, "Invalid email or password")) {
            log.warn("Bad login attempt on {} {}: {}", request.getMethod(), request.getRequestURI(), message);
            return response(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", message, request);
        }
        if (containsIgnoreCase(message, "has been deactivated")) {
            return response(HttpStatus.FORBIDDEN, "ACCOUNT_DEACTIVATED", message, request);
        }
        if (containsIgnoreCase(message, "invalid or expired verification code")) {
            return badRequest("INVALID_OTP", message, request);
        }
        if (containsIgnoreCase(message, "could not send the verification code email")
                || containsIgnoreCase(message, "unable to deliver the temporary password email")
                || containsIgnoreCase(message, "passwords do not match")
                || containsIgnoreCase(message, "activation failed")) {
            return badRequest("BAD_REQUEST", message, request);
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
                || containsIgnoreCase(message, "only authorized")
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
        return containsIgnoreCase(message, "already registered")
                || containsIgnoreCase(message, "already exists")
                || containsIgnoreCase(message, "duplicate");
    }

    /** Client-side mistakes (bad argument, illegal state, malformed value) — never a server fault. */
    private boolean isBadInput(Exception ex, String message) {
        return ex instanceof IllegalArgumentException
                || ex instanceof IllegalStateException
                || containsIgnoreCase(message, "is required")
                || containsIgnoreCase(message, "must be")
                || containsIgnoreCase(message, "not allowed")
                || containsIgnoreCase(message, "invalid");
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
