package com.rra.audit.controller;

import java.util.List;

import com.rra.audit.dto.AuditRecommendationRequest;
import com.rra.audit.dto.AuditRecommendationResponse;
import com.rra.audit.dto.BulkAuditRecommendationRequest;
import com.rra.audit.dto.BulkAuditRecommendationResponse;
import com.rra.common.security.CurrentUser;
import com.rra.audit.service.QmsAuditService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/qms-audits")
public class QmsAuditController {

    private final QmsAuditService service;

    public QmsAuditController(QmsAuditService service) {
        this.service = service;
    }

    @GetMapping
    public ResponseEntity<List<AuditRecommendationResponse>> list(
            @CurrentUser String userEmail,
            @RequestHeader(value = "Authorization", required = false) String authToken) {
        return ResponseEntity.ok(service.list(userEmail, authToken));
    }

    @PostMapping
    public ResponseEntity<AuditRecommendationResponse> create(
            @RequestBody AuditRecommendationRequest request,
            @CurrentUser String userEmail,
            @RequestHeader(value = "Authorization", required = false) String authToken) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(request, userEmail, authToken));
    }

    @PostMapping("/bulk")
    public ResponseEntity<BulkAuditRecommendationResponse> createBulk(
            @RequestBody BulkAuditRecommendationRequest request,
            @CurrentUser String userEmail,
            @RequestHeader(value = "Authorization", required = false) String authToken) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.createBulk(request, userEmail, authToken));
    }
}
