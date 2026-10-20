package com.rra.ops.controller;

import java.util.List;
import java.util.Map;

import com.rra.ops.security.OpsAccessPolicy;
import com.rra.ops.service.OpsService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/ops")
public class OpsController {

    private final OpsService opsService;
    private final OpsAccessPolicy accessPolicy;

    public OpsController(OpsService opsService, OpsAccessPolicy accessPolicy) {
        this.opsService = opsService;
        this.accessPolicy = accessPolicy;
    }

    @GetMapping("/health")
    public ResponseEntity<Map<String, Object>> health() {
        accessPolicy.requireAdmin();
        return ResponseEntity.ok(opsService.platformHealth());
    }

    @GetMapping("/services")
    public ResponseEntity<List<Map<String, Object>>> services() {
        accessPolicy.requireAdmin();
        return ResponseEntity.ok(opsService.serviceRegistry());
    }
}