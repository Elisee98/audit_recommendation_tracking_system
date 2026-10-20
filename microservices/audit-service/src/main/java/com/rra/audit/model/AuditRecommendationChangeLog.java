package com.rra.audit.model;

import java.time.LocalDateTime;

import jakarta.persistence.*;

@Entity
@Table(name = "audit_recommendation_change_logs")
public class AuditRecommendationChangeLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "recommendation_id", nullable = false)
    private AuditRecommendation recommendation;

    @Column(name = "changed_by_email", nullable = false)
    private String changedByEmail;

    @Column(name = "changed_by_name")
    private String changedByName;

    @Column(name = "changed_at", nullable = false)
    private LocalDateTime changedAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "change_type", nullable = false)
    private ChangeType changeType;

    @Column(name = "field_name")
    private String fieldName;

    @Column(name = "old_value", columnDefinition = "TEXT")
    private String oldValue;

    @Column(name = "new_value", columnDefinition = "TEXT")
    private String newValue;

    @Column(name = "justification", columnDefinition = "TEXT")
    private String justification;

    @PrePersist
    protected void onCreate() {
        if (changedAt == null) {
            changedAt = LocalDateTime.now();
        }
    }

    public enum ChangeType {
        CREATED,
        UPDATED,
        IMPLEMENTATION_STATUS_CHANGED,
        WORKFLOW_STATUS_CHANGED,
        DEADLINE_MODIFIED,
        REASSIGNED,
        DEPARTMENT_ASSESSMENT_CHANGED
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public AuditRecommendation getRecommendation() { return recommendation; }
    public void setRecommendation(AuditRecommendation recommendation) { this.recommendation = recommendation; }

    public String getChangedByEmail() { return changedByEmail; }
    public void setChangedByEmail(String changedByEmail) { this.changedByEmail = changedByEmail; }

    public String getChangedByName() { return changedByName; }
    public void setChangedByName(String changedByName) { this.changedByName = changedByName; }

    public LocalDateTime getChangedAt() { return changedAt; }
    public void setChangedAt(LocalDateTime changedAt) { this.changedAt = changedAt; }

    public ChangeType getChangeType() { return changeType; }
    public void setChangeType(ChangeType changeType) { this.changeType = changeType; }

    public String getFieldName() { return fieldName; }
    public void setFieldName(String fieldName) { this.fieldName = fieldName; }

    public String getOldValue() { return oldValue; }
    public void setOldValue(String oldValue) { this.oldValue = oldValue; }

    public String getNewValue() { return newValue; }
    public void setNewValue(String newValue) { this.newValue = newValue; }

    public String getJustification() { return justification; }
    public void setJustification(String justification) { this.justification = justification; }
}