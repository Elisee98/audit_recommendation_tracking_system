package com.rra.audit.model;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.*;
import org.hibernate.annotations.SQLRestriction;

import com.rra.audit.exception.BusinessRuleException;

@Entity
@Table(name = "audit_recommendations")
@SQLRestriction("is_deleted IS NOT TRUE")
public class AuditRecommendation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true, nullable = false)
    private String recommendationNumber;

    @Column(name = "create_request_key", unique = true, length = 100)
    private String createRequestKey;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String auditTeam;

    @Column(nullable = false)
    private String auditType;

    private String auditEngagementTitle;

    @Column(nullable = false)
    private String reportTitle;

    @Column(columnDefinition = "TEXT")
    private String reportScope;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String findingTitle;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String findingDescription;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String recommendation;

    @Column(columnDefinition = "TEXT")
    private String recommendationDetail;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private RecommendationType recommendationType;

    private String category;

    @Column(columnDefinition = "TEXT")
    private String correctiveActions;

    private String implementationTimeline;

    private LocalDate deadline;

    private LocalDate initialDeadline;

    private LocalDate actualImplementationDate;

    private String responsibleDepartment;

    private String responsibleDivision;

    private String responsibleUnit;

    @Column(columnDefinition = "TEXT")
    private String responsibleStaff;

    /** Granular routing target (new dispatch pipeline); partially nullable for legacy flat-department records. */
    private String targetDepartment;

    private String targetDivision;

    private String targetUnit;

    /** Comma-separated auditee identifiers assigned by the department DIRECTOR after IA dispatch. */

    /**
     * Comma-separated responsible-auditor emails assigned to this recommendation
     * by the department director after IA dispatch (or immediately on creation).
     * The validation queue for an auditor is driven by this field + workflow
     * status — never by the uploader alone.
     */
    @Column(columnDefinition = "TEXT")
    private String assignedAuditorEmails;
    private String assignedAuditeeIds;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ImplementationStatus implementationStatus = ImplementationStatus.PENDING;

    @Column(columnDefinition = "TEXT")
    private String implementationStatusJustification;

    @Column(columnDefinition = "TEXT")
    private String auditorFollowUp;

    @ElementCollection
    @CollectionTable(name = "recommendation_activities", joinColumns = @JoinColumn(name = "recommendation_id"))
    @Column(name = "activity")
    private List<String> activities = new ArrayList<>();

    private String assignedFocalPerson;

    private String assignedImplementingStaff;

    private String validationAuditor;

    @Convert(converter = WorkflowStatusConverter.class)
    @Column(nullable = false)
    private WorkflowStatus workflowStatus = WorkflowStatus.DRAFT;

    @Enumerated(EnumType.STRING)
    private ValidationStatus validationStatus;

    @Column(columnDefinition = "TEXT")
    private String directorComment;

    @Column(columnDefinition = "TEXT")
    private String auditorReturnComment;

    @Column(nullable = false)
    private String status = "PENDING";

    private Long parentRecommendationId;

    private String uploadedByUserEmail;

    private String validatedByUserEmail;

    private LocalDateTime uploadedAt;

    private LocalDateTime submittedAt;

    private LocalDateTime dispatchedAt;

    private LocalDateTime validatedAt;

    @Column(nullable = false)
    private Boolean isDeleted = false;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    @Column(nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
        if (recommendationNumber == null) {
            recommendationNumber = "AR-" + java.util.UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        }
        if (findingDescription == null && description != null) {
            findingDescription = description;
        }
        if (workflowStatus == null) {
            workflowStatus = WorkflowStatus.DRAFT;
        }
        if (recommendationType == null) {
            throw new BusinessRuleException("Recommendation type is required");
        }
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }

    public enum RecommendationType {
        IA, EA, QMS_IA, QMS_EA, OAG;

        public static RecommendationType fromString(String value) {
            if (value == null) return IA;
            String normalized = value.trim().toUpperCase().replace("/", "_").replace("-", "_");
            for (RecommendationType type : values()) {
                if (type.name().equals(normalized)) return type;
            }
            return IA;
        }
    }

    public enum ImplementationStatus {
        PENDING, IN_PROGRESS, PARTIALLY_IMPLEMENTED, FULLY_IMPLEMENTED,
        NOT_IMPLEMENTED, NOT_APPLICABLE, BEYOND_RRA_MANAGEMENT_CONTROL
    }

    public enum WorkflowStatus {
        DRAFT, PENDING_DISPATCH, FORWARDED_TO_INTERNAL_AUDIT, ASSIGNED_TO_DEPARTMENT_DIRECTOR,
        ASSIGNED_TO_FOCAL_PERSON, ASSIGNED_TO_STAFF,
        RETURNED_TO_FOCAL_PERSON, SUBMITTED_FOR_VALIDATION, RETURNED_BY_AUDITOR,
        RETURNED_BY_DIRECTOR, AUDITOR_VALIDATED, PROPOSED_TO_DIRECTOR,
        RETURNED_TO_AUDITOR, VALIDATED_BY_DIRECTOR
    }

    public enum ValidationStatus {
        FULLY_IMPLEMENTED, PARTIALLY_IMPLEMENTED, NOT_IMPLEMENTED,
        NOT_APPLICABLE, BEYOND_RRA_MANAGEMENT_CONTROL
    }

    // --- Getters and Setters ---
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getRecommendationNumber() { return recommendationNumber; }
    public void setRecommendationNumber(String recommendationNumber) { this.recommendationNumber = recommendationNumber; }
    public String getCreateRequestKey() { return createRequestKey; }
    public void setCreateRequestKey(String createRequestKey) { this.createRequestKey = createRequestKey; }

    public String getAuditTeam() { return auditTeam; }
    public void setAuditTeam(String auditTeam) { this.auditTeam = auditTeam; }

    public String getAuditType() { return auditType; }
    public void setAuditType(String auditType) { this.auditType = auditType; }

    public String getAuditEngagementTitle() { return auditEngagementTitle; }
    public void setAuditEngagementTitle(String auditEngagementTitle) { this.auditEngagementTitle = auditEngagementTitle; }

    public String getReportTitle() { return reportTitle; }
    public void setReportTitle(String reportTitle) { this.reportTitle = reportTitle; }

    public String getReportScope() { return reportScope; }
    public void setReportScope(String reportScope) { this.reportScope = reportScope; }

    public String getFindingTitle() { return findingTitle; }
    public void setFindingTitle(String findingTitle) { this.findingTitle = findingTitle; }

    public String getFindingDescription() { return findingDescription; }
    public void setFindingDescription(String findingDescription) { this.findingDescription = findingDescription; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getRecommendation() { return recommendation; }
    public void setRecommendation(String recommendation) { this.recommendation = recommendation; }

    public String getRecommendationDetail() { return recommendationDetail; }
    public void setRecommendationDetail(String recommendationDetail) { this.recommendationDetail = recommendationDetail; }

    public RecommendationType getRecommendationType() { return recommendationType; }
    public void setRecommendationType(RecommendationType recommendationType) { this.recommendationType = recommendationType; }

    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }

    public String getCorrectiveActions() { return correctiveActions; }
    public void setCorrectiveActions(String correctiveActions) { this.correctiveActions = correctiveActions; }

    public String getImplementationTimeline() { return implementationTimeline; }
    public void setImplementationTimeline(String implementationTimeline) { this.implementationTimeline = implementationTimeline; }

    public LocalDate getDeadline() { return deadline; }
    public void setDeadline(LocalDate deadline) { this.deadline = deadline; }

    public LocalDate getInitialDeadline() { return initialDeadline; }
    public void setInitialDeadline(LocalDate initialDeadline) { this.initialDeadline = initialDeadline; }

    public LocalDate getActualImplementationDate() { return actualImplementationDate; }
    public void setActualImplementationDate(LocalDate actualImplementationDate) { this.actualImplementationDate = actualImplementationDate; }

    public String getResponsibleDepartment() { return responsibleDepartment; }
    public void setResponsibleDepartment(String responsibleDepartment) { this.responsibleDepartment = responsibleDepartment; }

    public String getResponsibleDivision() { return responsibleDivision; }
    public void setResponsibleDivision(String responsibleDivision) { this.responsibleDivision = responsibleDivision; }

    public String getResponsibleUnit() { return responsibleUnit; }
    public void setResponsibleUnit(String responsibleUnit) { this.responsibleUnit = responsibleUnit; }

    public String getResponsibleStaff() { return responsibleStaff; }
    public void setResponsibleStaff(String responsibleStaff) { this.responsibleStaff = responsibleStaff; }

    public String getTargetDepartment() { return targetDepartment; }
    public void setTargetDepartment(String targetDepartment) { this.targetDepartment = targetDepartment; }

    public String getTargetDivision() { return targetDivision; }
    public void setTargetDivision(String targetDivision) { this.targetDivision = targetDivision; }

    public String getTargetUnit() { return targetUnit; }
    public void setTargetUnit(String targetUnit) { this.targetUnit = targetUnit; }

    public String getAssignedAuditorEmails() { return assignedAuditorEmails; }
    public void setAssignedAuditorEmails(String assignedAuditorEmails) { this.assignedAuditorEmails = assignedAuditorEmails; }
    public String getAssignedAuditeeIds() { return assignedAuditeeIds; }
    public void setAssignedAuditeeIds(String assignedAuditeeIds) { this.assignedAuditeeIds = assignedAuditeeIds; }

    public ImplementationStatus getImplementationStatus() { return implementationStatus; }
    public void setImplementationStatus(ImplementationStatus implementationStatus) { this.implementationStatus = implementationStatus; }

    public String getImplementationStatusJustification() { return implementationStatusJustification; }
    public void setImplementationStatusJustification(String implementationStatusJustification) { this.implementationStatusJustification = implementationStatusJustification; }

    public String getAuditorFollowUp() { return auditorFollowUp; }
    public void setAuditorFollowUp(String auditorFollowUp) { this.auditorFollowUp = auditorFollowUp; }

    public List<String> getActivities() { return activities; }
    public void setActivities(List<String> activities) { this.activities = activities; }

    public String getAssignedFocalPerson() { return assignedFocalPerson; }
    public void setAssignedFocalPerson(String assignedFocalPerson) { this.assignedFocalPerson = assignedFocalPerson; }

    public String getAssignedImplementingStaff() { return assignedImplementingStaff; }
    public void setAssignedImplementingStaff(String assignedImplementingStaff) { this.assignedImplementingStaff = assignedImplementingStaff; }

    public String getValidationAuditor() { return validationAuditor; }
    public void setValidationAuditor(String validationAuditor) { this.validationAuditor = validationAuditor; }

    public WorkflowStatus getWorkflowStatus() { return workflowStatus; }
    public void setWorkflowStatus(WorkflowStatus workflowStatus) { this.workflowStatus = workflowStatus; }

    public ValidationStatus getValidationStatus() { return validationStatus; }
    public void setValidationStatus(ValidationStatus validationStatus) { this.validationStatus = validationStatus; }

    public String getDirectorComment() { return directorComment; }
    public void setDirectorComment(String directorComment) { this.directorComment = directorComment; }

    public String getAuditorReturnComment() { return auditorReturnComment; }
    public void setAuditorReturnComment(String auditorReturnComment) { this.auditorReturnComment = auditorReturnComment; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public Long getParentRecommendationId() { return parentRecommendationId; }
    public void setParentRecommendationId(Long parentRecommendationId) { this.parentRecommendationId = parentRecommendationId; }

    public String getUploadedByUserEmail() { return uploadedByUserEmail; }
    public void setUploadedByUserEmail(String uploadedByUserEmail) { this.uploadedByUserEmail = uploadedByUserEmail; }

    public String getValidatedByUserEmail() { return validatedByUserEmail; }
    public void setValidatedByUserEmail(String validatedByUserEmail) { this.validatedByUserEmail = validatedByUserEmail; }

    public LocalDateTime getUploadedAt() { return uploadedAt; }
    public void setUploadedAt(LocalDateTime uploadedAt) { this.uploadedAt = uploadedAt; }

    public LocalDateTime getSubmittedAt() { return submittedAt; }
    public void setSubmittedAt(LocalDateTime submittedAt) { this.submittedAt = submittedAt; }

    public LocalDateTime getDispatchedAt() { return dispatchedAt; }
    public void setDispatchedAt(LocalDateTime dispatchedAt) { this.dispatchedAt = dispatchedAt; }

    public LocalDateTime getValidatedAt() { return validatedAt; }
    public void setValidatedAt(LocalDateTime validatedAt) { this.validatedAt = validatedAt; }

    public Boolean getIsDeleted() { return isDeleted; }
    public void setIsDeleted(Boolean isDeleted) { this.isDeleted = isDeleted; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
