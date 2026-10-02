package com.rra.audit.dto;

import java.time.LocalDateTime;

public class ChangeLogResponse {

    private Long id;
    private Long recommendationId;
    private String changedByEmail;
    private String changedByName;
    private LocalDateTime changedAt;
    private String changeType;
    private String fieldName;
    private String oldValue;
    private String newValue;
    private String justification;

    public ChangeLogResponse() {}

    public ChangeLogResponse(Long id, Long recommendationId, String changedByEmail, String changedByName,
                             LocalDateTime changedAt, String changeType, String fieldName,
                             String oldValue, String newValue, String justification) {
        this.id = id;
        this.recommendationId = recommendationId;
        this.changedByEmail = changedByEmail;
        this.changedByName = changedByName;
        this.changedAt = changedAt;
        this.changeType = changeType;
        this.fieldName = fieldName;
        this.oldValue = oldValue;
        this.newValue = newValue;
        this.justification = justification;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getRecommendationId() { return recommendationId; }
    public void setRecommendationId(Long recommendationId) { this.recommendationId = recommendationId; }

    public String getChangedByEmail() { return changedByEmail; }
    public void setChangedByEmail(String changedByEmail) { this.changedByEmail = changedByEmail; }

    public String getChangedByName() { return changedByName; }
    public void setChangedByName(String changedByName) { this.changedByName = changedByName; }

    public LocalDateTime getChangedAt() { return changedAt; }
    public void setChangedAt(LocalDateTime changedAt) { this.changedAt = changedAt; }

    public String getChangeType() { return changeType; }
    public void setChangeType(String changeType) { this.changeType = changeType; }

    public String getFieldName() { return fieldName; }
    public void setFieldName(String fieldName) { this.fieldName = fieldName; }

    public String getOldValue() { return oldValue; }
    public void setOldValue(String oldValue) { this.oldValue = oldValue; }

    public String getNewValue() { return newValue; }
    public void setNewValue(String newValue) { this.newValue = newValue; }

    public String getJustification() { return justification; }
    public void setJustification(String justification) { this.justification = justification; }
}
