package com.rra.audit.controller;

import java.util.List;

import com.rra.audit.dto.AuditRecommendationRequest;
import com.rra.audit.dto.AuditRecommendationResponse;
import com.rra.audit.dto.AuditeeAssignmentRequest;
import com.rra.audit.dto.BulkAuditRecommendationRequest;
import com.rra.audit.dto.BulkAuditRecommendationResponse;
import com.rra.audit.dto.ChangeLogResponse;
import com.rra.audit.dto.DeadlineUpdateRequest;
import com.rra.audit.dto.InternalAuditDispatchRequest;
import com.rra.audit.dto.ReassignRecommendationRequest;
import com.rra.audit.dto.WorkflowUpdateRequest;
import com.rra.audit.security.CurrentUser;
import com.rra.audit.service.AuditRecommendationService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/audit-recommendations")
public class AuditRecommendationController {

    private final AuditRecommendationService service;

    public AuditRecommendationController(AuditRecommendationService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<AuditRecommendationResponse> createRecommendation(
            @RequestBody AuditRecommendationRequest request,
            @CurrentUser String userEmail,
            @RequestHeader(value = "Authorization", required = false) String authToken) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(service.createRecommendation(request, userEmail, authToken));
    }

    @PostMapping("/bulk")
    public ResponseEntity<BulkAuditRecommendationResponse> createBulkRecommendations(
            @RequestBody BulkAuditRecommendationRequest request,
            @CurrentUser String userEmail,
            @RequestHeader(value = "Authorization", required = false) String authToken) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(service.createBulkRecommendations(request, userEmail, authToken));
    }

    @GetMapping("/{id}")
    public ResponseEntity<AuditRecommendationResponse> getRecommendationById(
            @PathVariable Long id,
            @CurrentUser String userEmail,
            @RequestHeader(value = "Authorization", required = false) String authToken) {
        return ResponseEntity.ok(service.getRecommendationById(id, userEmail, authToken));
    }

    @GetMapping
    public ResponseEntity<List<AuditRecommendationResponse>> getAllRecommendations(
            @CurrentUser String userEmail,
            @RequestHeader(value = "Authorization", required = false) String authToken) {
        return ResponseEntity.ok(service.getAllRecommendations(userEmail, authToken));
    }

    @PutMapping("/{id}")
    public ResponseEntity<AuditRecommendationResponse> updateRecommendation(
            @PathVariable Long id,
            @RequestBody AuditRecommendationRequest request,
            @CurrentUser String userEmail,
            @RequestHeader(value = "Authorization", required = false) String authToken) {
        return ResponseEntity.ok(service.updateRecommendation(id, request, userEmail, authToken));
    }

    @PutMapping("/{id}/workflow")
    public ResponseEntity<AuditRecommendationResponse> updateWorkflowStatus(
            @PathVariable Long id,
            @RequestBody WorkflowUpdateRequest request,
            @CurrentUser String userEmail,
            @RequestHeader(value = "Authorization", required = false) String authToken) {
        return ResponseEntity.ok(service.updateWorkflowStatus(id, request, userEmail, authToken));
    }

    @PostMapping("/{id}/dispatch")
    public ResponseEntity<AuditRecommendationResponse> dispatchToDepartment(
            @PathVariable Long id,
            @CurrentUser String userEmail,
            @RequestHeader(value = "Authorization", required = false) String authToken) {
        return ResponseEntity.ok(service.dispatchToDepartment(id, userEmail, authToken));
    }

    @PostMapping("/{id}/dispatch-ia-review")
    public ResponseEntity<AuditRecommendationResponse> internalAuditDirectorDispatch(
            @PathVariable Long id,
            @RequestBody InternalAuditDispatchRequest request,
            @CurrentUser String userEmail,
            @RequestHeader(value = "Authorization", required = false) String authToken) {
        return ResponseEntity.ok(service.internalAuditDirectorDispatch(id, request, userEmail, authToken));
    }

    @PostMapping("/{id}/assign-auditees")
    public ResponseEntity<AuditRecommendationResponse> assignToAuditees(
            @PathVariable Long id,
            @RequestBody AuditeeAssignmentRequest request,
            @CurrentUser String userEmail,
            @RequestHeader(value = "Authorization", required = false) String authToken) {
        return ResponseEntity.ok(service.assignToAuditees(id, request, userEmail, authToken));
    }

    @PostMapping("/{id}/reassign")
    public ResponseEntity<AuditRecommendationResponse> reassignRecommendation(
            @PathVariable Long id,
            @RequestBody ReassignRecommendationRequest request,
            @CurrentUser String userEmail,
            @RequestHeader(value = "Authorization", required = false) String authToken) {
        return ResponseEntity.ok(service.reassignRecommendation(id, request, userEmail, authToken));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteRecommendation(
            @PathVariable Long id,
            @CurrentUser String userEmail,
            @RequestHeader(value = "Authorization", required = false) String authToken) {
        service.deleteRecommendation(id, userEmail, authToken);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/{id}/deadline")
    public ResponseEntity<AuditRecommendationResponse> updateDeadline(
            @PathVariable Long id,
            @RequestBody DeadlineUpdateRequest request,
            @CurrentUser String userEmail,
            @RequestHeader(value = "Authorization", required = false) String authToken) {
        return ResponseEntity.ok(service.updateDeadline(id, request, userEmail, authToken));
    }

    @GetMapping("/{id}/change-logs")
    public ResponseEntity<List<ChangeLogResponse>> getChangeLogs(
            @PathVariable Long id,
            @CurrentUser String userEmail,
            @RequestHeader(value = "Authorization", required = false) String authToken) {
        return ResponseEntity.ok(service.getChangeLogs(id, userEmail, authToken));
    }
}