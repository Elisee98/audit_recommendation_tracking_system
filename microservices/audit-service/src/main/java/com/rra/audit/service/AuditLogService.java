package com.rra.audit.service;

import java.time.LocalDateTime;

import com.rra.audit.model.AuditLog;
import com.rra.audit.repository.AuditLogRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

@Service
public class AuditLogService {

    private final AuditLogRepository repository;

    public AuditLogService(AuditLogRepository repository) { this.repository = repository; }

    @Async
    public void log(String userEmail, String action, String endpoint, String httpMethod,
                    String ipAddress, String userAgent, Integer statusCode, String details, Long durationMs) {
        AuditLog entry = new AuditLog();
        entry.setUserEmail(userEmail); entry.setAction(action); entry.setEndpoint(endpoint);
        entry.setHttpMethod(httpMethod); entry.setIpAddress(ipAddress); entry.setUserAgent(userAgent);
        entry.setStatusCode(statusCode); entry.setDetails(details); entry.setDurationMs(durationMs);
        repository.save(entry);
    }

    public Page<AuditLog> list(String userEmail, String action, LocalDateTime start,
                               LocalDateTime end, Pageable pageable) {
        if (userEmail != null && !userEmail.isBlank()) return repository.findByUserEmailOrderByTimestampDesc(userEmail, pageable);
        if (action != null && !action.isBlank()) return repository.findByActionOrderByTimestampDesc(action, pageable);
        if (start != null && end != null) return repository.findByTimestampBetweenOrderByTimestampDesc(start, end, pageable);
        return repository.findAllByOrderByTimestampDesc(pageable);
    }
}
