package auca.ac.rw.audit.controller;

import auca.ac.rw.audit.dto.DepartmentResponseRequest;
import auca.ac.rw.audit.dto.DepartmentResponseResponse;
import auca.ac.rw.audit.service.DepartmentResponseService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/department-responses")
@RequiredArgsConstructor
public class DepartmentResponseController {
    private final DepartmentResponseService responseService;

    @PostMapping("/recommendation/{recommendationId}")
    public ResponseEntity<?> createOrUpdateResponse(
            @PathVariable Long recommendationId,
            @RequestBody DepartmentResponseRequest request,
            @RequestHeader(value = "X-User-Email", required = false) String userEmail) {
        try {
            DepartmentResponseResponse response = responseService.createOrUpdateResponse(recommendationId, request, userEmail);
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(new ErrorResponse(e.getMessage()));
        }
    }

    @PostMapping("/recommendation/{recommendationId}/submit")
    public ResponseEntity<?> submitToAuditor(
            @PathVariable Long recommendationId,
            @RequestHeader(value = "X-User-Email", required = false) String userEmail) {
        try {
            DepartmentResponseResponse response = responseService.submitToAuditor(recommendationId, userEmail);
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(new ErrorResponse(e.getMessage()));
        }
    }

    @PostMapping("/{responseId}/validate")
    public ResponseEntity<?> validateByAuditor(
            @PathVariable Long responseId,
            @RequestParam boolean approved,
            @RequestParam(required = false) String implementationStatus,
            @RequestParam(required = false) String comment,
            @RequestHeader(value = "X-User-Email", required = false) String userEmail) {
        try {
            DepartmentResponseResponse response = responseService.validateByAuditor(responseId, approved, implementationStatus, comment, userEmail);
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(new ErrorResponse(e.getMessage()));
        }
    }

    @PostMapping("/{responseId}/validate-by-director")
    public ResponseEntity<?> validateByDirector(
            @PathVariable Long responseId,
            @RequestParam String validationStatus,
            @RequestParam(required = false) String comment,
            @RequestHeader(value = "X-User-Email", required = false) String userEmail) {
        try {
            DepartmentResponseResponse response = responseService.validateByDirector(responseId, validationStatus, comment, userEmail);
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(new ErrorResponse(e.getMessage()));
        }
    }

    @PostMapping("/{responseId}/return-by-director")
    public ResponseEntity<?> returnByDirector(
            @PathVariable Long responseId,
            @RequestParam(required = false) String comment,
            @RequestHeader(value = "X-User-Email", required = false) String userEmail) {
        try {
            DepartmentResponseResponse response = responseService.returnByDirector(responseId, comment, userEmail);
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(new ErrorResponse(e.getMessage()));
        }
    }

    @GetMapping("/recommendation/{recommendationId}")
    public ResponseEntity<?> getResponseByRecommendationId(
            @PathVariable Long recommendationId,
            @RequestHeader(value = "X-User-Email", required = false) String userEmail) {
        try {
            DepartmentResponseResponse response = responseService.getResponseByRecommendationId(recommendationId, userEmail);
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(new ErrorResponse(e.getMessage()));
        }
    }

    @GetMapping("/pending")
    public ResponseEntity<?> getPendingResponses(
            @RequestHeader(value = "X-User-Email", required = false) String userEmail) {
        try {
            List<DepartmentResponseResponse> responses = responseService.getPendingResponses(userEmail);
            return ResponseEntity.ok(responses);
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
