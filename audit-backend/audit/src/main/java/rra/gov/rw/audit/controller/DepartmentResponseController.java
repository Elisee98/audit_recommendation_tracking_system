package rra.gov.rw.audit.controller;

import rra.gov.rw.audit.dto.DepartmentResponseRequest;
import rra.gov.rw.audit.dto.DepartmentResponseResponse;
import rra.gov.rw.audit.security.CurrentUser;
import rra.gov.rw.audit.service.DepartmentResponseService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/department-responses")
@RequiredArgsConstructor
public class DepartmentResponseController {
    private final DepartmentResponseService responseService;

    @PostMapping("/recommendation/{recommendationId}")
    public ResponseEntity<DepartmentResponseResponse> createOrUpdateResponse(
            @PathVariable Long recommendationId,
            @RequestBody DepartmentResponseRequest request,
            @CurrentUser String userEmail) {
        DepartmentResponseResponse response = responseService.createOrUpdateResponse(recommendationId, request, userEmail);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/recommendation/{recommendationId}/submit")
    public ResponseEntity<DepartmentResponseResponse> submitToAuditor(
            @PathVariable Long recommendationId,
            @CurrentUser String userEmail) {
        DepartmentResponseResponse response = responseService.submitToAuditor(recommendationId, userEmail);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/{responseId}/validate")
    public ResponseEntity<DepartmentResponseResponse> validateByAuditor(
            @PathVariable Long responseId,
            @RequestParam boolean approved,
            @RequestParam(required = false) String implementationStatus,
            @RequestParam(required = false) String comment,
            @CurrentUser String userEmail) {
        DepartmentResponseResponse response = responseService.validateByAuditor(responseId, approved, implementationStatus, comment, userEmail);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/{responseId}/validate-by-director")
    public ResponseEntity<DepartmentResponseResponse> validateByDirector(
            @PathVariable Long responseId,
            @RequestParam String validationStatus,
            @RequestParam(required = false) String comment,
            @CurrentUser String userEmail) {
        DepartmentResponseResponse response = responseService.validateByDirector(responseId, validationStatus, comment, userEmail);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/{responseId}/return-by-director")
    public ResponseEntity<DepartmentResponseResponse> returnByDirector(
            @PathVariable Long responseId,
            @RequestParam(required = false) String comment,
            @CurrentUser String userEmail) {
        DepartmentResponseResponse response = responseService.returnByDirector(responseId, comment, userEmail);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/recommendation/{recommendationId}")
    public ResponseEntity<DepartmentResponseResponse> getResponseByRecommendationId(
            @PathVariable Long recommendationId,
            @CurrentUser String userEmail) {
        DepartmentResponseResponse response = responseService.getResponseByRecommendationId(recommendationId, userEmail);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/pending")
    public ResponseEntity<List<DepartmentResponseResponse>> getPendingResponses(
            @CurrentUser String userEmail) {
        List<DepartmentResponseResponse> responses = responseService.getPendingResponses(userEmail);
        return ResponseEntity.ok(responses);
    }

}
