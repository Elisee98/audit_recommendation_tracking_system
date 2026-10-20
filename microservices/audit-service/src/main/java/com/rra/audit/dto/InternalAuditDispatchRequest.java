package com.rra.audit.dto;

public class InternalAuditDispatchRequest {

    private String focalPersonEmail;
    private String comment;

    public String getFocalPersonEmail() { return focalPersonEmail; }
    public void setFocalPersonEmail(String focalPersonEmail) { this.focalPersonEmail = focalPersonEmail; }

    public String getComment() { return comment; }
    public void setComment(String comment) { this.comment = comment; }
}
