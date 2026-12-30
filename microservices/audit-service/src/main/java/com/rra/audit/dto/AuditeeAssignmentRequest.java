package com.rra.audit.dto;

import java.util.List;

public class AuditeeAssignmentRequest {

    private List<Long> auditeeIds;
    private List<String> auditeeEmails;
    private String comment;

    public List<Long> getAuditeeIds() { return auditeeIds; }
    public void setAuditeeIds(List<Long> auditeeIds) { this.auditeeIds = auditeeIds; }

    public List<String> getAuditeeEmails() { return auditeeEmails; }
    public void setAuditeeEmails(List<String> auditeeEmails) { this.auditeeEmails = auditeeEmails; }

    public String getComment() { return comment; }
    public void setComment(String comment) { this.comment = comment; }
}