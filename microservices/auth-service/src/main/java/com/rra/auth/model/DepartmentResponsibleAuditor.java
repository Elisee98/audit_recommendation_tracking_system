package com.rra.auth.model;

import java.time.LocalDateTime;
import jakarta.persistence.*;

@Entity
@Table(name = "department_responsible_auditors", uniqueConstraints =
        @UniqueConstraint(name = "uq_department_auditor", columnNames = {"department", "auditor_email"}))
public class DepartmentResponsibleAuditor {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(nullable = false) private String department;
    @Column(name = "auditor_email", nullable = false) private String auditorEmail;
    @Column(name = "assigned_by", nullable = false) private String assignedBy;
    @Column(name = "assigned_at", nullable = false) private LocalDateTime assignedAt;
    @Column(nullable = false) private boolean active = true;
    @PrePersist void onCreate() { if (assignedAt == null) assignedAt = LocalDateTime.now(); }
    public Long getId() { return id; }
    public String getDepartment() { return department; }
    public void setDepartment(String department) { this.department = department; }
    public String getAuditorEmail() { return auditorEmail; }
    public void setAuditorEmail(String auditorEmail) { this.auditorEmail = auditorEmail; }
    public String getAssignedBy() { return assignedBy; }
    public void setAssignedBy(String assignedBy) { this.assignedBy = assignedBy; }
    public LocalDateTime getAssignedAt() { return assignedAt; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
}
