package com.rra.auth.audit;

import java.time.LocalDateTime;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import com.rra.auth.model.User;

/**
 * Persists an operational audit trail for security-relevant events (login,
 * registration, user administration, password resets, ...).
 *
 * <p>Every entry is written to the local {@code audit_log} table AND emitted as
 * a structured log line. The per-request correlation id flows into both so the
 * two traces line up in the central logging pipeline.</p>
 */
@Service
public class AuditLogger {

    public static final String OUTCOME_SUCCESS = "SUCCESS";
    public static final String OUTCOME_FAILURE = "FAILURE";

    private static final String SERVICE_NAME = "auth-service";
    private static final Logger log = LoggerFactory.getLogger(AuditLogger.class);

    private final AuditLogRepository repository;

    public AuditLogger(AuditLogRepository repository) {
        this.repository = repository;
    }

    public void record(User actor, String action, String resourceType, String resourceId,
                       String outcome, String detail) {
        record(actor == null ? null : actor.getId(),
                actor == null ? null : actor.getEmail(),
                action, resourceType, resourceId, outcome, detail);
    }

    public void recordAnonymously(String actorEmail, String action, String resourceType,
                                  String resourceId, String outcome, String detail) {
        record(null, actorEmail, action, resourceType, resourceId, outcome, detail);
    }

    public void recordChange(User actor, String action, String resourceType, String resourceId,
                             String fieldName, String oldValue, String newValue, String description) {
        AuditLogEntry entry = new AuditLogEntry();
        entry.setTimestamp(LocalDateTime.now());
        entry.setServiceName(SERVICE_NAME);
        entry.setAction(action);
        entry.setActorId(actor == null ? null : actor.getId());
        entry.setActorEmail(actor == null ? null : actor.getEmail());
        entry.setResourceType(resourceType);
        entry.setResourceId(resourceId);
        entry.setOutcome(OUTCOME_SUCCESS);
        entry.setDetail(description);
        entry.setFieldName(fieldName);
        entry.setOldValue(oldValue);
        entry.setNewValue(newValue);
        entry.setCorrelationId(MDC.get("correlationId"));

        repository.save(entry);
        log.info("audit.change action={} resourceType={} resourceId={} field={} old={} new={} actor={}",
                action, resourceType, resourceId, fieldName, oldValue, newValue,
                actor == null ? null : actor.getEmail());
    }

    public void record(Long actorId, String actorEmail, String action, String resourceType,
                       String resourceId, String outcome, String detail) {
        AuditLogEntry entry = new AuditLogEntry();
        entry.setTimestamp(LocalDateTime.now());
        entry.setServiceName(SERVICE_NAME);
        entry.setAction(action);
        entry.setActorId(actorId);
        entry.setActorEmail(actorEmail);
        entry.setResourceType(resourceType);
        entry.setResourceId(resourceId);
        entry.setOutcome(outcome);
        entry.setDetail(detail);
        entry.setCorrelationId(MDC.get("correlationId"));

        repository.save(entry);
        log.info("audit.event action={} outcome={} resourceType={} resourceId={} actor={} detail={}",
                action, outcome, resourceType, resourceId, actorEmail, detail);
    }

    public List<AuditLogEntry> recent(String action, String actorEmail, int limit) {
        PageRequest pageable = PageRequest.of(0, Math.min(Math.max(limit, 1), 500));
        if (action != null && !action.isBlank() && actorEmail != null && !actorEmail.isBlank()) {
            return repository.findByActionAndActorEmailOrderByTimestampDesc(action, actorEmail, pageable);
        }
        if (action != null && !action.isBlank()) {
            return repository.findByActionOrderByTimestampDesc(action, pageable);
        }
        if (actorEmail != null && !actorEmail.isBlank()) {
            return repository.findByActorEmailOrderByTimestampDesc(actorEmail, pageable);
        }
        return repository.findAllByOrderByTimestampDesc(pageable);
    }
}