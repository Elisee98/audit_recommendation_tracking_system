package com.rra.audit.dto;

public class DepartmentResponseRequest {

    private String implementationActivities;
    private String personCarriedOut;
    private String description;
    private String comment;
    private String departmentClaimedStatus;
    private String departmentClaimedStatusJustification;

    public String getImplementationActivities() { return implementationActivities; }
    public void setImplementationActivities(String implementationActivities) { this.implementationActivities = implementationActivities; }

    public String getPersonCarriedOut() { return personCarriedOut; }
    public void setPersonCarriedOut(String personCarriedOut) { this.personCarriedOut = personCarriedOut; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getComment() { return comment; }
    public void setComment(String comment) { this.comment = comment; }

    public String getDepartmentClaimedStatus() { return departmentClaimedStatus; }
    public void setDepartmentClaimedStatus(String departmentClaimedStatus) { this.departmentClaimedStatus = departmentClaimedStatus; }

    public String getDepartmentClaimedStatusJustification() { return departmentClaimedStatusJustification; }
    public void setDepartmentClaimedStatusJustification(String departmentClaimedStatusJustification) { this.departmentClaimedStatusJustification = departmentClaimedStatusJustification; }
}
