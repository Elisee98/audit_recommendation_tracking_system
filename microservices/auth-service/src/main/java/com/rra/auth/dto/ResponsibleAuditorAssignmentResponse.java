package com.rra.auth.dto;

import java.time.LocalDateTime;

/**
 * One department and its responsible auditor(s), for the admin overview.
 *
 * <p>Assignments stay department-level by design: several departments have a
 * single department-wide focal person with no unit, and the unit on a
 * recommendation drives Unit Director visibility rather than auditor routing.
 */
public class ResponsibleAuditorAssignmentResponse {

    private String department;
    private String auditorEmail;
    private String auditorName;
    private String assignedBy;
    private LocalDateTime assignedAt;

    public ResponsibleAuditorAssignmentResponse() {}

    public ResponsibleAuditorAssignmentResponse(String department, String auditorEmail, String auditorName,
                                               String assignedBy, LocalDateTime assignedAt) {
        this.department = department;
        this.auditorEmail = auditorEmail;
        this.auditorName = auditorName;
        this.assignedBy = assignedBy;
        this.assignedAt = assignedAt;
    }

    public String getDepartment() { return department; }
    public void setDepartment(String department) { this.department = department; }

    public String getAuditorEmail() { return auditorEmail; }
    public void setAuditorEmail(String auditorEmail) { this.auditorEmail = auditorEmail; }

    public String getAuditorName() { return auditorName; }
    public void setAuditorName(String auditorName) { this.auditorName = auditorName; }

    public String getAssignedBy() { return assignedBy; }
    public void setAssignedBy(String assignedBy) { this.assignedBy = assignedBy; }

    public LocalDateTime getAssignedAt() { return assignedAt; }
    public void setAssignedAt(LocalDateTime assignedAt) { this.assignedAt = assignedAt; }
}