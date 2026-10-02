package com.rra.audit.dto;

import java.time.LocalDateTime;

public class MeetingRequestDto {

    private Long auditRecommendationId;
    private String recipientEmail;
    private String meetingSubject;
    private String meetingDescription;
    private String meetingType;
    private LocalDateTime proposedDateTime;

    public Long getAuditRecommendationId() { return auditRecommendationId; }
    public void setAuditRecommendationId(Long auditRecommendationId) { this.auditRecommendationId = auditRecommendationId; }

    public String getRecipientEmail() { return recipientEmail; }
    public void setRecipientEmail(String recipientEmail) { this.recipientEmail = recipientEmail; }

    public String getMeetingSubject() { return meetingSubject; }
    public void setMeetingSubject(String meetingSubject) { this.meetingSubject = meetingSubject; }

    public String getMeetingDescription() { return meetingDescription; }
    public void setMeetingDescription(String meetingDescription) { this.meetingDescription = meetingDescription; }

    public String getMeetingType() { return meetingType; }
    public void setMeetingType(String meetingType) { this.meetingType = meetingType; }

    public LocalDateTime getProposedDateTime() { return proposedDateTime; }
    public void setProposedDateTime(LocalDateTime proposedDateTime) { this.proposedDateTime = proposedDateTime; }
}
