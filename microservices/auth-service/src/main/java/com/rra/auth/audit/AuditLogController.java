package com.rra.auth.audit;

import java.util.List;
import java.util.stream.Collectors;

import org.springframework.web.bind.annotation.*;

import com.rra.auth.logging.ApiErrorResponse;

@RestController
@RequestMapping("/api/audit-logs")
public class AuditLogController {

    private final AuditLogger auditLogger;

    public AuditLogController(AuditLogger auditLogger) {
        this.auditLogger = auditLogger;
    }

    @GetMapping
    public List<AuditLogResponse> list(@RequestParam(defaultValue = "100") int limit,
                                       @RequestParam(required = false) String action,
                                       @RequestParam(required = false) String actorEmail) {
        return auditLogger.recent(action, actorEmail, limit).stream()
                .map(AuditLogResponse::new)
                .collect(Collectors.toList());
    }
}