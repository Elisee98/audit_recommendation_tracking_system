package com.rra.audit.model;

import java.time.LocalDateTime;

import jakarta.persistence.*;

@Entity
@Table(name = "audit_logs", indexes = {
        @Index(name = "idx_audit_logs_timestamp", columnList = "timestamp"),
        @Index(name = "idx_audit_logs_user_email", columnList = "user_email"),
        @Index(name = "idx_audit_logs_action", columnList = "action")
})
public class AuditLog {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false) private LocalDateTime timestamp;
    @Column(name = "user_email") private String userEmail;
    @Column(nullable = false) private String action;
    private String endpoint;
    @Column(name = "http_method") private String httpMethod;
    @Column(name = "ip_address") private String ipAddress;
    @Column(name = "user_agent") private String userAgent;
    @Column(name = "status_code") private Integer statusCode;
    @Column(length = 2000) private String details;
    @Column(name = "duration_ms") private Long durationMs;

    @PrePersist protected void onCreate() { if (timestamp == null) timestamp = LocalDateTime.now(); }
    public Long getId() { return id; }
    public LocalDateTime getTimestamp() { return timestamp; }
    public String getUserEmail() { return userEmail; }
    public void setUserEmail(String value) { userEmail = value; }
    public String getAction() { return action; }
    public void setAction(String value) { action = value; }
    public String getEndpoint() { return endpoint; }
    public void setEndpoint(String value) { endpoint = value; }
    public String getHttpMethod() { return httpMethod; }
    public void setHttpMethod(String value) { httpMethod = value; }
    public String getIpAddress() { return ipAddress; }
    public void setIpAddress(String value) { ipAddress = value; }
    public String getUserAgent() { return userAgent; }
    public void setUserAgent(String value) { userAgent = value; }
    public Integer getStatusCode() { return statusCode; }
    public void setStatusCode(Integer value) { statusCode = value; }
    public String getDetails() { return details; }
    public void setDetails(String value) { details = value; }
    public Long getDurationMs() { return durationMs; }
    public void setDurationMs(Long value) { durationMs = value; }
}
