package com.rra.audit.dto;

public class RequesterMeetingActionDto {

    private String status;
    private java.time.LocalDateTime proposedDateTime;

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public java.time.LocalDateTime getProposedDateTime() { return proposedDateTime; }
    public void setProposedDateTime(java.time.LocalDateTime proposedDateTime) { this.proposedDateTime = proposedDateTime; }
}
