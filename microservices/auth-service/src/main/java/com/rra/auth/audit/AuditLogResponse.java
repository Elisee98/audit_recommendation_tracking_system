package com.rra.auth.audit;

import java.time.LocalDateTime;

public class AuditLogResponse {

    private Long id;
    private LocalDateTime timestamp;
    private String action;
    private String actorEmail;
    private String resourceType;
    private String resourceId;
    private String outcome;
    private String detail;
    private String correlationId;

    public AuditLogResponse() {}

    public AuditLogResponse(AuditLogEntry entry) {
        this.id = entry.getId();
        this.timestamp = entry.getTimestamp();
        this.action = entry.getAction();
        this.actorEmail = entry.getActorEmail();
        this.resourceType = entry.getResourceType();
        this.resourceId = entry.getResourceId();
        this.outcome = entry.getOutcome();
        this.detail = entry.getDetail();
        this.correlationId = entry.getCorrelationId();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public LocalDateTime getTimestamp() { return timestamp; }
    public void setTimestamp(LocalDateTime timestamp) { this.timestamp = timestamp; }

    public String getAction() { return action; }
    public void setAction(String action) { this.action = action; }

    public String getActorEmail() { return actorEmail; }
    public void setActorEmail(String actorEmail) { this.actorEmail = actorEmail; }

    public String getResourceType() { return resourceType; }
    public void setResourceType(String resourceType) { this.resourceType = resourceType; }

    public String getResourceId() { return resourceId; }
    public void setResourceId(String resourceId) { this.resourceId = resourceId; }

    public String getOutcome() { return outcome; }
    public void setOutcome(String outcome) { this.outcome = outcome; }

    public String getDetail() { return detail; }
    public void setDetail(String detail) { this.detail = detail; }

    public String getCorrelationId() { return correlationId; }
    public void setCorrelationId(String correlationId) { this.correlationId = correlationId; }
}