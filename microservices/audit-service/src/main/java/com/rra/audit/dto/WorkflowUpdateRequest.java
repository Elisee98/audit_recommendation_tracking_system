package com.rra.audit.dto;

import jakarta.validation.constraints.NotNull;

public class WorkflowUpdateRequest {

    private String workflowStatus;
    private String validationStatus;
    private String focalPerson;
    private String implementingStaff;
    private String validationAuditor;
    private String comment;

    public String getWorkflowStatus() { return workflowStatus; }
    public void setWorkflowStatus(String workflowStatus) { this.workflowStatus = workflowStatus; }

    public String getValidationStatus() { return validationStatus; }
    public void setValidationStatus(String validationStatus) { this.validationStatus = validationStatus; }

    public String getFocalPerson() { return focalPerson; }
    public void setFocalPerson(String focalPerson) { this.focalPerson = focalPerson; }

    public String getImplementingStaff() { return implementingStaff; }
    public void setImplementingStaff(String implementingStaff) { this.implementingStaff = implementingStaff; }

    public String getValidationAuditor() { return validationAuditor; }
    public void setValidationAuditor(String validationAuditor) { this.validationAuditor = validationAuditor; }

    public String getComment() { return comment; }
    public void setComment(String comment) { this.comment = comment; }
}
