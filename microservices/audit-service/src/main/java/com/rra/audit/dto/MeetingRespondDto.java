package com.rra.audit.dto;

public class MeetingRespondDto {

    private String status;
    private String comment;
    private java.time.LocalDateTime counterProposedDateTime;

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getComment() { return comment; }
    public void setComment(String comment) { this.comment = comment; }

    public java.time.LocalDateTime getCounterProposedDateTime() { return counterProposedDateTime; }
    public void setCounterProposedDateTime(java.time.LocalDateTime counterProposedDateTime) { this.counterProposedDateTime = counterProposedDateTime; }
}
