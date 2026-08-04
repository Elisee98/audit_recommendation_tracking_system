package auca.ac.rw.audit.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import java.util.Map;

/**
 * Catches exceptions that Spring MVC would otherwise handle without CORS headers,
 * causing the browser to report "Failed to fetch" instead of a useful message.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    @Value("${cors.allowed-origins:http://localhost:3000}")
    private String allowedOrigins;

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<Map<String, String>> handleMaxUploadSize(MaxUploadSizeExceededException ex) {
        String origin = allowedOrigins.split(",")[0].trim();
        return ResponseEntity
                .status(HttpStatus.PAYLOAD_TOO_LARGE)
                .header("Access-Control-Allow-Origin", origin)
                .header("Access-Control-Allow-Credentials", "true")
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("message", "File is too large. Maximum allowed size is 50 MB."));
    }

    /** 403 for auditees (or any caller) denied access to a recommendation that is not yet dispatched. */
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<Map<String, String>> handleAccessDenied(AccessDeniedException ex) {
        String origin = allowedOrigins.split(",")[0].trim();
        return ResponseEntity
                .status(HttpStatus.FORBIDDEN)
                .header("Access-Control-Allow-Origin", origin)
                .header("Access-Control-Allow-Credentials", "true")
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("message", ex.getMessage() != null ? ex.getMessage() : "Access denied"));
    }
}
