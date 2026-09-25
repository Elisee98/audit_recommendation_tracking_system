package com.rra.audit.dto;

import java.time.LocalDateTime;

public class MeetingResponse {

    private Long id;
    private Long auditRecommendationId;
    private String recipientEmail;
    private String recipientName;
    private String meetingSubject;
    private String meetingDescription;
    private String meetingType;
    private LocalDateTime proposedDateTime;
    private String requestedBy;
    private String requesterName;
    private String status;
    private LocalDateTime createdAt;
    private LocalDateTime counterProposedDateTime;
    private LocalDateTime respondedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getAuditRecommendationId() { return auditRecommendationId; }
    public void setAuditRecommendationId(Long auditRecommendationId) { this.auditRecommendationId = auditRecommendationId; }

    public String getRecipientEmail() { return recipientEmail; }
    public void setRecipientEmail(String recipientEmail) { this.recipientEmail = recipientEmail; }

    public String getRecipientName() { return recipientName; }
    public void setRecipientName(String recipientName) { this.recipientName = recipientName; }

    public String getMeetingSubject() { return meetingSubject; }
    public void setMeetingSubject(String meetingSubject) { this.meetingSubject = meetingSubject; }

    public String getMeetingDescription() { return meetingDescription; }
    public void setMeetingDescription(String meetingDescription) { this.meetingDescription = meetingDescription; }

    public String getMeetingType() { return meetingType; }
    public void setMeetingType(String meetingType) { this.meetingType = meetingType; }

    public LocalDateTime getProposedDateTime() { return proposedDateTime; }
    public void setProposedDateTime(LocalDateTime proposedDateTime) { this.proposedDateTime = proposedDateTime; }

    public String getRequestedBy() { return requestedBy; }
    public void setRequestedBy(String requestedBy) { this.requestedBy = requestedBy; }

    public String getRequesterName() { return requesterName; }
    public void setRequesterName(String requesterName) { this.requesterName = requesterName; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public LocalDateTime getCounterProposedDateTime() { return counterProposedDateTime; }
    public void setCounterProposedDateTime(LocalDateTime counterProposedDateTime) { this.counterProposedDateTime = counterProposedDateTime; }

    public LocalDateTime getRespondedAt() { return respondedAt; }
    public void setRespondedAt(LocalDateTime respondedAt) { this.respondedAt = respondedAt; }
}
