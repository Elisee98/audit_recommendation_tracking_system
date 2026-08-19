package rra.gov.rw.audit.controller;

import rra.gov.rw.audit.dto.AuditRecommendationRequest;
import rra.gov.rw.audit.dto.AuditRecommendationResponse;
import rra.gov.rw.audit.dto.BulkAuditRecommendationRequest;
import rra.gov.rw.audit.dto.BulkAuditRecommendationResponse;
import rra.gov.rw.audit.dto.ChangeLogResponse;
import rra.gov.rw.audit.dto.DeadlineUpdateRequest;
import rra.gov.rw.audit.dto.ReassignRecommendationRequest;
import rra.gov.rw.audit.dto.WorkflowUpdateRequest;
import rra.gov.rw.audit.security.CurrentUser;
import rra.gov.rw.audit.service.AuditRecommendationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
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
            @CurrentUser String userEmail) {
        AuditRecommendationResponse response = auditRecommendationService.createRecommendation(request, userEmail);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PostMapping("/bulk")
    public ResponseEntity<?> createBulkRecommendations(
            @RequestBody BulkAuditRecommendationRequest request,
            @CurrentUser String userEmail) {
        BulkAuditRecommendationResponse response = auditRecommendationService.createBulkRecommendations(request, userEmail);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/{id}")
    public ResponseEntity<?> getRecommendationById(
            @PathVariable Long id,
            @CurrentUser String userEmail) {
        AuditRecommendationResponse response = auditRecommendationService.getRecommendationById(id, userEmail);
        return ResponseEntity.ok(response);
    }

    @GetMapping
    public ResponseEntity<?> getAllRecommendations(
            @CurrentUser String userEmail) {
        List<AuditRecommendationResponse> recommendations = auditRecommendationService.getAllRecommendations(userEmail);
        return ResponseEntity.ok(recommendations);
    }

    @PutMapping("/{id}")
    public ResponseEntity<?> updateRecommendation(
            @PathVariable Long id,
            @RequestBody AuditRecommendationRequest request,
            @CurrentUser String userEmail) {
        AuditRecommendationResponse response = auditRecommendationService.updateRecommendation(id, request, userEmail);
        return ResponseEntity.ok(response);
    }

    @PutMapping("/{id}/workflow")
    public ResponseEntity<?> updateWorkflowStatus(
            @PathVariable Long id,
            @RequestBody WorkflowUpdateRequest request,
            @CurrentUser String userEmail) {
        AuditRecommendationResponse response = auditRecommendationService.updateWorkflowStatus(id, request, userEmail);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/{id}/dispatch")
    public ResponseEntity<?> dispatchToDepartment(
            @PathVariable Long id,
            @CurrentUser String userEmail) {
        AuditRecommendationResponse response = auditRecommendationService.dispatchToDepartment(id, userEmail);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/{id}/reassign")
    public ResponseEntity<?> reassignRecommendation(
            @PathVariable Long id,
            @RequestBody ReassignRecommendationRequest request,
            @CurrentUser String userEmail) {
        AuditRecommendationResponse response = auditRecommendationService.reassignRecommendation(id, request, userEmail);
        return ResponseEntity.ok(response);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<?> deleteRecommendation(
            @PathVariable Long id,
            @CurrentUser String userEmail) {
        auditRecommendationService.deleteRecommendation(id, userEmail);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/{id}/deadline")
    public ResponseEntity<?> updateDeadline(
            @PathVariable Long id,
            @Valid @RequestBody DeadlineUpdateRequest request,
            @CurrentUser String userEmail) {
        AuditRecommendationResponse response = auditRecommendationService.updateDeadline(id, request, userEmail);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/{id}/change-logs")
    public ResponseEntity<?> getChangeLogs(
            @PathVariable Long id,
            @CurrentUser String userEmail) {
        List<ChangeLogResponse> changeLogs = auditRecommendationService.getChangeLogs(id, userEmail);
        return ResponseEntity.ok(changeLogs);
    }

}
