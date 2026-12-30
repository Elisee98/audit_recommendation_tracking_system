package com.rra.audit.controller;

import java.util.List;

import com.rra.audit.dto.DepartmentResponseRequest;
import com.rra.audit.dto.DepartmentResponseResponse;
import com.rra.common.security.CurrentUser;
import com.rra.audit.service.DepartmentResponseService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/department-responses")
public class DepartmentResponseController {

    private final DepartmentResponseService service;

    public DepartmentResponseController(DepartmentResponseService service) {
        this.service = service;
    }

    @PostMapping("/recommendation/{recommendationId}")
    public ResponseEntity<DepartmentResponseResponse> createOrUpdateResponse(
            @PathVariable Long recommendationId,
            @RequestBody DepartmentResponseRequest request,
            @CurrentUser String userEmail,
            @RequestHeader(value = "Authorization", required = false) String authToken) {
        return ResponseEntity.ok(service.createOrUpdateResponse(recommendationId, request, userEmail, authToken));
    }

    @PostMapping("/recommendation/{recommendationId}/submit")
    public ResponseEntity<DepartmentResponseResponse> submitToAuditor(
            @PathVariable Long recommendationId,
            @CurrentUser String userEmail,
            @RequestHeader(value = "Authorization", required = false) String authToken) {
        return ResponseEntity.ok(service.submitToAuditor(recommendationId, userEmail, authToken));
    }

    @PostMapping("/{responseId}/validate")
    public ResponseEntity<DepartmentResponseResponse> validateByAuditor(
            @PathVariable Long responseId,
            @RequestParam boolean approved,
            @RequestParam(required = false) String implementationStatus,
            @RequestParam(required = false) String comment,
            @CurrentUser String userEmail,
            @RequestHeader(value = "Authorization", required = false) String authToken) {
        return ResponseEntity.ok(service.validateByAuditor(responseId, approved, implementationStatus, comment, userEmail, authToken));
    }

    @PostMapping("/{responseId}/validate-by-director")
    public ResponseEntity<DepartmentResponseResponse> validateByDirector(
            @PathVariable Long responseId,
            @RequestParam String validationStatus,
            @RequestParam(required = false) String comment,
            @CurrentUser String userEmail,
            @RequestHeader(value = "Authorization", required = false) String authToken) {
        return ResponseEntity.ok(service.validateByDirector(responseId, validationStatus, comment, userEmail, authToken));
    }

    @PostMapping("/{responseId}/return-by-director")
    public ResponseEntity<DepartmentResponseResponse> returnByDirector(
            @PathVariable Long responseId,
            @RequestParam(required = false) String comment,
            @CurrentUser String userEmail,
            @RequestHeader(value = "Authorization", required = false) String authToken) {
        return ResponseEntity.ok(service.returnByDirector(responseId, comment, userEmail, authToken));
    }

    @GetMapping("/recommendation/{recommendationId}")
    public ResponseEntity<DepartmentResponseResponse> getResponseByRecommendationId(
            @PathVariable Long recommendationId,
            @CurrentUser String userEmail,
            @RequestHeader(value = "Authorization", required = false) String authToken) {
        return ResponseEntity.ok(service.getResponseByRecommendationId(recommendationId, userEmail, authToken));
    }

    @GetMapping("/pending")
    public ResponseEntity<List<DepartmentResponseResponse>> getPendingResponses(
            @CurrentUser String userEmail,
            @RequestHeader(value = "Authorization", required = false) String authToken) {
        return ResponseEntity.ok(service.getPendingResponses(userEmail, authToken));
    }
}