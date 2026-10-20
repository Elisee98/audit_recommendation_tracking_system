package com.rra.audit.model;

import java.time.LocalDateTime;

import jakarta.persistence.*;

@Entity
@Table(name = "department_responses")
public class DepartmentResponse {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "recommendation_id", nullable = false)
    private AuditRecommendation recommendation;

    @Column(name = "implementation_activities", columnDefinition = "TEXT")
    private String implementationActivities;

    @Column(name = "person_carried_out")
    private String personCarriedOut;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "comment", columnDefinition = "TEXT")
    private String comment;

    // Parallel validation (auditor + director validate independently; director wins).
    @Enumerated(EnumType.STRING)
    @Column(name = "auditor_verdict")
    private AuditRecommendation.ImplementationStatus auditorVerdict;

    @Column(name = "auditor_comment", columnDefinition = "TEXT")
    private String auditorComment;

    @Column(name = "auditor_validated_by")
    private String auditorValidatedBy;

    @Column(name = "auditor_validated_by_name")
    private String auditorValidatedByName;

    @Column(name = "auditor_validated_at")
    private LocalDateTime auditorValidatedAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "director_verdict")
    private AuditRecommendation.ValidationStatus directorVerdict;

    @Column(name = "director_comment", columnDefinition = "TEXT")
    private String directorComment;

    @Column(name = "director_validated_by")
    private String directorValidatedBy;

    @Column(name = "director_validated_at")
    private LocalDateTime directorValidatedAt;

    /**
     * The responsible department's own implementation assessment, captured when
     * the focal person submits or resubmits their evidence. Independent of
     * {@link #auditorVerdict} and of the recommendation's tracked
     * {@code implementationStatus}, which Internal Audit owns.
     */
    @Enumerated(EnumType.STRING)
    @Column(name = "department_claimed_status")
    private AuditRecommendation.ImplementationStatus departmentClaimedStatus;

    @Column(name = "department_claimed_status_justification", columnDefinition = "TEXT")
    private String departmentClaimedStatusJustification;

    @Column(name = "department_claimed_status_by")
    private String departmentClaimedStatusBy;

    @Column(name = "department_claimed_status_by_name")
    private String departmentClaimedStatusByName;

    @Column(name = "department_claimed_status_at")
    private LocalDateTime departmentClaimedStatusAt;

    @Column(name = "submitted_by_email")
    private String submittedByEmail;
    @Column(name = "submitted_by_name")
    private String submittedByName;

    @Column(name = "submitted_at")
    private LocalDateTime submittedAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private ResponseStatus status;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
        if (status == null) {
            status = ResponseStatus.DRAFT;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }

    public enum ResponseStatus {
        DRAFT,
        SUBMITTED_TO_AUDITOR,
        VALIDATED_BY_AUDITOR,
        SENT_TO_DIRECTOR,
        VALIDATED_BY_DIRECTOR,
        RETURNED_TO_DEPARTMENT
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public AuditRecommendation getRecommendation() { return recommendation; }
    public void setRecommendation(AuditRecommendation recommendation) { this.recommendation = recommendation; }

    public String getImplementationActivities() { return implementationActivities; }
    public void setImplementationActivities(String implementationActivities) { this.implementationActivities = implementationActivities; }

    public String getPersonCarriedOut() { return personCarriedOut; }
    public void setPersonCarriedOut(String personCarriedOut) { this.personCarriedOut = personCarriedOut; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getComment() { return comment; }
    public void setComment(String comment) { this.comment = comment; }

    public AuditRecommendation.ImplementationStatus getAuditorVerdict() { return auditorVerdict; }
    public void setAuditorVerdict(AuditRecommendation.ImplementationStatus auditorVerdict) { this.auditorVerdict = auditorVerdict; }

    public String getAuditorComment() { return auditorComment; }
    public void setAuditorComment(String auditorComment) { this.auditorComment = auditorComment; }

    public String getAuditorValidatedBy() { return auditorValidatedBy; }
    public void setAuditorValidatedBy(String auditorValidatedBy) { this.auditorValidatedBy = auditorValidatedBy; }
    public String getAuditorValidatedByName() { return auditorValidatedByName; }
    public void setAuditorValidatedByName(String auditorValidatedByName) { this.auditorValidatedByName = auditorValidatedByName; }

    public LocalDateTime getAuditorValidatedAt() { return auditorValidatedAt; }
    public void setAuditorValidatedAt(LocalDateTime auditorValidatedAt) { this.auditorValidatedAt = auditorValidatedAt; }

    public AuditRecommendation.ValidationStatus getDirectorVerdict() { return directorVerdict; }
    public void setDirectorVerdict(AuditRecommendation.ValidationStatus directorVerdict) { this.directorVerdict = directorVerdict; }

    public String getDirectorComment() { return directorComment; }
    public void setDirectorComment(String directorComment) { this.directorComment = directorComment; }

    public String getDirectorValidatedBy() { return directorValidatedBy; }
    public void setDirectorValidatedBy(String directorValidatedBy) { this.directorValidatedBy = directorValidatedBy; }

    public LocalDateTime getDirectorValidatedAt() { return directorValidatedAt; }
    public void setDirectorValidatedAt(LocalDateTime directorValidatedAt) { this.directorValidatedAt = directorValidatedAt; }

    public AuditRecommendation.ImplementationStatus getDepartmentClaimedStatus() { return departmentClaimedStatus; }
    public void setDepartmentClaimedStatus(AuditRecommendation.ImplementationStatus departmentClaimedStatus) { this.departmentClaimedStatus = departmentClaimedStatus; }

    public String getDepartmentClaimedStatusJustification() { return departmentClaimedStatusJustification; }
    public void setDepartmentClaimedStatusJustification(String departmentClaimedStatusJustification) { this.departmentClaimedStatusJustification = departmentClaimedStatusJustification; }

    public String getDepartmentClaimedStatusBy() { return departmentClaimedStatusBy; }
    public void setDepartmentClaimedStatusBy(String departmentClaimedStatusBy) { this.departmentClaimedStatusBy = departmentClaimedStatusBy; }

    public String getDepartmentClaimedStatusByName() { return departmentClaimedStatusByName; }
    public void setDepartmentClaimedStatusByName(String departmentClaimedStatusByName) { this.departmentClaimedStatusByName = departmentClaimedStatusByName; }

    public LocalDateTime getDepartmentClaimedStatusAt() { return departmentClaimedStatusAt; }
    public void setDepartmentClaimedStatusAt(LocalDateTime departmentClaimedStatusAt) { this.departmentClaimedStatusAt = departmentClaimedStatusAt; }

    public String getSubmittedByEmail() { return submittedByEmail; }
    public void setSubmittedByEmail(String submittedByEmail) { this.submittedByEmail = submittedByEmail; }

    public String getSubmittedByName() { return submittedByName; }
    public void setSubmittedByName(String submittedByName) { this.submittedByName = submittedByName; }

    public LocalDateTime getSubmittedAt() { return submittedAt; }
    public void setSubmittedAt(LocalDateTime submittedAt) { this.submittedAt = submittedAt; }

    public ResponseStatus getStatus() { return status; }
    public void setStatus(ResponseStatus status) { this.status = status; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
