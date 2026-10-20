package com.rra.audit.dto;

import java.time.LocalDateTime;

public class ReminderResponse {

    private Long id;
    private Long auditRecommendationId;
    private String recipientEmail;
    private String recipientName;
    private String reminderMessage;
    private String sentBy;
    private String senderName;
    private LocalDateTime sentAt;
    private Boolean emailSent;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getAuditRecommendationId() { return auditRecommendationId; }
    public void setAuditRecommendationId(Long auditRecommendationId) { this.auditRecommendationId = auditRecommendationId; }

    public String getRecipientEmail() { return recipientEmail; }
    public void setRecipientEmail(String recipientEmail) { this.recipientEmail = recipientEmail; }

    public String getRecipientName() { return recipientName; }
    public void setRecipientName(String recipientName) { this.recipientName = recipientName; }

    public String getReminderMessage() { return reminderMessage; }
    public void setReminderMessage(String reminderMessage) { this.reminderMessage = reminderMessage; }

    public String getSentBy() { return sentBy; }
    public void setSentBy(String sentBy) { this.sentBy = sentBy; }

    public String getSenderName() { return senderName; }
    public void setSenderName(String senderName) { this.senderName = senderName; }

    public LocalDateTime getSentAt() { return sentAt; }
    public void setSentAt(LocalDateTime sentAt) { this.sentAt = sentAt; }

    public Boolean getEmailSent() { return emailSent; }
    public void setEmailSent(Boolean emailSent) { this.emailSent = emailSent; }
}
