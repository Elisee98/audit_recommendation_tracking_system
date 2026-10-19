package com.rra.audit.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public class AuditRecommendationResponse {

    private Long id;
    private String recommendationNumber;
    private Long parentRecommendationId;
    private String auditTeam;
    private String auditType;
    private String auditEngagementTitle;
    private String reportTitle;
    private String reportScope;
    private String findingTitle;
    private String description;
    private String recommendation;
    private String recommendationDetail;
    private String recommendationType;
    private String category;
    private String correctiveActions;
    private String implementationTimeline;
    private LocalDate deadline;
    private LocalDate initialDeadline;
    private LocalDate actualImplementationDate;
    private String responsibleDepartment;
    private String responsibleDivision;
    private String responsibleUnit;
    private String responsibleStaff;
    private String targetDepartment;
    private String targetDivision;
    private String targetUnit;
    private String assignedAuditeeIds;
    private String assignedAuditorEmails;
    public String getAssignedAuditorEmails() { return assignedAuditorEmails; }
    public void setAssignedAuditorEmails(String assignedAuditorEmails) { this.assignedAuditorEmails = assignedAuditorEmails; }
    private String implementationStatus;
    private String implementationStatusJustification;
    private String auditorFollowUp;
    private List<String> activities;
    private String assignedFocalPerson;
    private String assignedImplementingStaff;
    private String validationAuditor;
    private String workflowStatus;
    private String validationStatus;
    private String directorComment;
    private String auditorReturnComment;
    private String status;
    private String uploadedByEmail;
    private String validatedByEmail;
    private LocalDateTime uploadedAt;
    private LocalDateTime submittedAt;
    private LocalDateTime dispatchedAt;
    private LocalDateTime validatedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getRecommendationNumber() { return recommendationNumber; }
    public void setRecommendationNumber(String recommendationNumber) { this.recommendationNumber = recommendationNumber; }

    public Long getParentRecommendationId() { return parentRecommendationId; }
    public void setParentRecommendationId(Long parentRecommendationId) { this.parentRecommendationId = parentRecommendationId; }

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

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getRecommendation() { return recommendation; }
    public void setRecommendation(String recommendation) { this.recommendation = recommendation; }

    public String getRecommendationDetail() { return recommendationDetail; }
    public void setRecommendationDetail(String recommendationDetail) { this.recommendationDetail = recommendationDetail; }

    public String getRecommendationType() { return recommendationType; }
    public void setRecommendationType(String recommendationType) { this.recommendationType = recommendationType; }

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

    public String getAssignedAuditeeIds() { return assignedAuditeeIds; }
    public void setAssignedAuditeeIds(String assignedAuditeeIds) { this.assignedAuditeeIds = assignedAuditeeIds; }

    public String getImplementationStatus() { return implementationStatus; }
    public void setImplementationStatus(String implementationStatus) { this.implementationStatus = implementationStatus; }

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

    public String getWorkflowStatus() { return workflowStatus; }
    public void setWorkflowStatus(String workflowStatus) { this.workflowStatus = workflowStatus; }

    public String getValidationStatus() { return validationStatus; }
    public void setValidationStatus(String validationStatus) { this.validationStatus = validationStatus; }

    public String getDirectorComment() { return directorComment; }
    public void setDirectorComment(String directorComment) { this.directorComment = directorComment; }

    public String getAuditorReturnComment() { return auditorReturnComment; }
    public void setAuditorReturnComment(String auditorReturnComment) { this.auditorReturnComment = auditorReturnComment; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getUploadedByEmail() { return uploadedByEmail; }
    public void setUploadedByEmail(String uploadedByEmail) { this.uploadedByEmail = uploadedByEmail; }

    public String getValidatedByEmail() { return validatedByEmail; }
    public void setValidatedByEmail(String validatedByEmail) { this.validatedByEmail = validatedByEmail; }

    public LocalDateTime getUploadedAt() { return uploadedAt; }
    public void setUploadedAt(LocalDateTime uploadedAt) { this.uploadedAt = uploadedAt; }

    public LocalDateTime getSubmittedAt() { return submittedAt; }
    public void setSubmittedAt(LocalDateTime submittedAt) { this.submittedAt = submittedAt; }

    public LocalDateTime getDispatchedAt() { return dispatchedAt; }
    public void setDispatchedAt(LocalDateTime dispatchedAt) { this.dispatchedAt = dispatchedAt; }

    public LocalDateTime getValidatedAt() { return validatedAt; }
    public void setValidatedAt(LocalDateTime validatedAt) { this.validatedAt = validatedAt; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
