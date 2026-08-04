package auca.ac.rw.audit.controller;

import auca.ac.rw.audit.dto.AuditRecommendationRequest;
import auca.ac.rw.audit.dto.AuditRecommendationResponse;
import auca.ac.rw.audit.dto.BulkAuditRecommendationRequest;
import auca.ac.rw.audit.dto.BulkAuditRecommendationResponse;
import auca.ac.rw.audit.dto.ChangeLogResponse;
import auca.ac.rw.audit.dto.DeadlineUpdateRequest;
import auca.ac.rw.audit.dto.ReassignRecommendationRequest;
import auca.ac.rw.audit.dto.WorkflowUpdateRequest;
import auca.ac.rw.audit.service.AuditRecommendationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/audit-recommendations")
@RequiredArgsConstructor
public class AuditRecommendationController {
    private final AuditRecommendationService auditRecommendationService;

    @PostMapping
    public ResponseEntity<?> createRecommendation(
            @RequestBody AuditRecommendationRequest request,
            @RequestHeader(value = "X-User-Email", required = false) String userEmail) {
        try {
            AuditRecommendationResponse response = auditRecommendationService.createRecommendation(request, userEmail);
            return ResponseEntity.status(HttpStatus.CREATED).body(response);
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(new ErrorResponse(e.getMessage()));
        }
    }

    @PostMapping("/bulk")
    public ResponseEntity<?> createBulkRecommendations(
            @RequestBody BulkAuditRecommendationRequest request,
            @RequestHeader(value = "X-User-Email", required = false) String userEmail) {
        try {
            BulkAuditRecommendationResponse response = auditRecommendationService.createBulkRecommendations(request, userEmail);
            return ResponseEntity.status(HttpStatus.CREATED).body(response);
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(new ErrorResponse(e.getMessage()));
        }
    }

    @GetMapping("/{id}")
    public ResponseEntity<?> getRecommendationById(
            @PathVariable Long id,
            @RequestHeader(value = "X-User-Email", required = false) String userEmail) {
        try {
            AuditRecommendationResponse response = auditRecommendationService.getRecommendationById(id, userEmail);
            return ResponseEntity.ok(response);
        } catch (AccessDeniedException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(new ErrorResponse(e.getMessage()));
        } catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(new ErrorResponse(e.getMessage()));
        }
    }

    @GetMapping
    public ResponseEntity<?> getAllRecommendations(
            @RequestHeader(value = "X-User-Email", required = false) String userEmail) {
        try {
            List<AuditRecommendationResponse> recommendations = auditRecommendationService.getAllRecommendations(userEmail);
            return ResponseEntity.ok(recommendations);
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(new ErrorResponse(e.getMessage()));
        }
    }

    @PutMapping("/{id}")
    public ResponseEntity<?> updateRecommendation(
            @PathVariable Long id,
            @RequestBody AuditRecommendationRequest request,
            @RequestHeader(value = "X-User-Email", required = false) String userEmail) {
        try {
            AuditRecommendationResponse response = auditRecommendationService.updateRecommendation(id, request, userEmail);
            return ResponseEntity.ok(response);
        } catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(new ErrorResponse(e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(new ErrorResponse(e.getMessage()));
        }
    }

    @PutMapping("/{id}/workflow")
    public ResponseEntity<?> updateWorkflowStatus(
            @PathVariable Long id,
            @RequestBody WorkflowUpdateRequest request,
            @RequestHeader(value = "X-User-Email", required = false) String userEmail) {
        try {
            AuditRecommendationResponse response = auditRecommendationService.updateWorkflowStatus(id, request, userEmail);
            return ResponseEntity.ok(response);
        } catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(new ErrorResponse(e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(new ErrorResponse(e.getMessage()));
        }
    }

    @PostMapping("/{id}/dispatch")
    public ResponseEntity<?> dispatchToDepartment(
            @PathVariable Long id,
            @RequestHeader(value = "X-User-Email", required = false) String userEmail) {
        try {
            AuditRecommendationResponse response = auditRecommendationService.dispatchToDepartment(id, userEmail);
            return ResponseEntity.ok(response);
        } catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(new ErrorResponse(e.getMessage()));
        }
    }

    @PostMapping("/{id}/reassign")
    public ResponseEntity<?> reassignRecommendation(
            @PathVariable Long id,
            @RequestBody ReassignRecommendationRequest request,
            @RequestHeader(value = "X-User-Email", required = false) String userEmail) {
        try {
            AuditRecommendationResponse response = auditRecommendationService.reassignRecommendation(id, request, userEmail);
            return ResponseEntity.ok(response);
        } catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(new ErrorResponse(e.getMessage()));
        }
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<?> deleteRecommendation(
            @PathVariable Long id,
            @RequestHeader(value = "X-User-Email", required = false) String userEmail) {
        try {
            auditRecommendationService.deleteRecommendation(id, userEmail);
            return ResponseEntity.noContent().build();
        } catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(new ErrorResponse(e.getMessage()));
        }
    }

    @PutMapping("/{id}/deadline")
    public ResponseEntity<?> updateDeadline(
            @PathVariable Long id,
            @Valid @RequestBody DeadlineUpdateRequest request,
            @RequestHeader(value = "X-User-Email", required = false) String userEmail) {
        try {
            AuditRecommendationResponse response = auditRecommendationService.updateDeadline(id, request, userEmail);
            return ResponseEntity.ok(response);
        } catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(new ErrorResponse(e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(new ErrorResponse(e.getMessage()));
        }
    }

    @GetMapping("/{id}/change-logs")
    public ResponseEntity<?> getChangeLogs(
            @PathVariable Long id,
            @RequestHeader(value = "X-User-Email", required = false) String userEmail) {
        try {
            List<ChangeLogResponse> changeLogs = auditRecommendationService.getChangeLogs(id, userEmail);
            return ResponseEntity.ok(changeLogs);
        } catch (AccessDeniedException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(new ErrorResponse(e.getMessage()));
        } catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(new ErrorResponse(e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(new ErrorResponse(e.getMessage()));
        }
    }

    private static class ErrorResponse {
        private String message;

        public ErrorResponse(String message) {
            this.message = message;
        }

        public String getMessage() {
            return message;
        }

        public void setMessage(String message) {
            this.message = message;
        }
    }
}

