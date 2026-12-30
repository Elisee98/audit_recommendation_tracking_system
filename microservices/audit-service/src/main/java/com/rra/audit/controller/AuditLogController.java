package com.rra.audit.controller;

import java.time.LocalDateTime;

import com.rra.audit.model.AuditLog;
import com.rra.audit.service.AuditLogService;
import com.rra.common.security.CurrentUser;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/audit-logs")
public class AuditLogController {

    private final AuditLogService service;
    public AuditLogController(AuditLogService service) { this.service = service; }

    @GetMapping
    public Page<AuditLog> list(@RequestParam(required = false) String action,
                               @RequestParam(required = false) String actorEmail,
                               @RequestParam(required = false) LocalDateTime start,
                               @RequestParam(required = false) LocalDateTime end,
                               @RequestParam(defaultValue = "0") int page,
                               @RequestParam(defaultValue = "100") int size,
                               @CurrentUser String userEmail) {
        return service.list(actorEmail, action, start, end, PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 500)));
    }
}
