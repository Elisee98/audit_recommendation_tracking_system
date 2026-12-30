package com.rra.audit.dto;

import java.time.LocalDate;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonAlias;

public class AuditRecommendationRequest {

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
    private String implementationStatus;
    private String implementationStatusJustification;
    private String auditorFollowUp;
    private List<String> activities;
    private String focalPerson;
    private String implementingStaff;
    private String validationAuditor;
    private String workflowStatus;
    private String validationStatus;
    private String targetDepartment;
    private String targetDivision;
    private String targetUnit;
    @JsonAlias("assignedAudotorEmails")
    private String assignedAuditorEmails;
    public String getAssignedAuditorEmails() { return assignedAuditorEmails; }
    public void setAssignedAuditorEmails(String assignedAuditorEmails) { this.assignedAuditorEmails = assignedAuditorEmails; }
    private List<String> assignedAuditeeEmails;
    private List<Long> linkedEvidenceIds;
    private String createRequestKey;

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

    public String getImplementationStatus() { return implementationStatus; }
    public void setImplementationStatus(String implementationStatus) { this.implementationStatus = implementationStatus; }

    public String getImplementationStatusJustification() { return implementationStatusJustification; }
    public void setImplementationStatusJustification(String implementationStatusJustification) { this.implementationStatusJustification = implementationStatusJustification; }

    public String getAuditorFollowUp() { return auditorFollowUp; }
    public void setAuditorFollowUp(String auditorFollowUp) { this.auditorFollowUp = auditorFollowUp; }

    public List<String> getActivities() { return activities; }
    public void setActivities(List<String> activities) { this.activities = activities; }

    public String getFocalPerson() { return focalPerson; }
    public void setFocalPerson(String focalPerson) { this.focalPerson = focalPerson; }

    public String getImplementingStaff() { return implementingStaff; }
    public void setImplementingStaff(String implementingStaff) { this.implementingStaff = implementingStaff; }

    public String getValidationAuditor() { return validationAuditor; }
    public void setValidationAuditor(String validationAuditor) { this.validationAuditor = validationAuditor; }

    public String getWorkflowStatus() { return workflowStatus; }
    public void setWorkflowStatus(String workflowStatus) { this.workflowStatus = workflowStatus; }

    public String getValidationStatus() { return validationStatus; }
    public void setValidationStatus(String validationStatus) { this.validationStatus = validationStatus; }

    public String getTargetDepartment() { return targetDepartment; }
    public void setTargetDepartment(String targetDepartment) { this.targetDepartment = targetDepartment; }

    public String getTargetDivision() { return targetDivision; }
    public void setTargetDivision(String targetDivision) { this.targetDivision = targetDivision; }

    public String getTargetUnit() { return targetUnit; }
    public void setTargetUnit(String targetUnit) { this.targetUnit = targetUnit; }

    public List<String> getAssignedAuditeeEmails() { return assignedAuditeeEmails; }
    public void setAssignedAuditeeEmails(List<String> assignedAuditeeEmails) { this.assignedAuditeeEmails = assignedAuditeeEmails; }

    public List<Long> getLinkedEvidenceIds() { return linkedEvidenceIds; }
    public void setLinkedEvidenceIds(List<Long> linkedEvidenceIds) { this.linkedEvidenceIds = linkedEvidenceIds; }
}
