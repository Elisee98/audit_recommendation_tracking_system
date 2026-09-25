package com.rra.audit.dto;

import java.util.List;

public class InternalAuditDispatchRequest {

    private String targetDepartment;
    private String targetDivision;
    private String targetUnit;
    private List<String> auditeeEmails;
    private String comment;

    public String getTargetDepartment() { return targetDepartment; }
    public void setTargetDepartment(String targetDepartment) { this.targetDepartment = targetDepartment; }

    public String getTargetDivision() { return targetDivision; }
    public void setTargetDivision(String targetDivision) { this.targetDivision = targetDivision; }

    public String getTargetUnit() { return targetUnit; }
    public void setTargetUnit(String targetUnit) { this.targetUnit = targetUnit; }

    public List<String> getAuditeeEmails() { return auditeeEmails; }
    public void setAuditeeEmails(List<String> auditeeEmails) { this.auditeeEmails = auditeeEmails; }

    public String getComment() { return comment; }
    public void setComment(String comment) { this.comment = comment; }
}
