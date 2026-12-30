package com.rra.report.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public class AuditRecommendationProjection {

    private Long id;
    private String recommendationNumber;
    private String auditEngagementTitle;
    private String reportTitle;
    private String findingTitle;
    private String recommendation;
    private String recommendationType;
    private String category;
    private String responsibleDepartment;
    private String responsibleDivision;
    private String responsibleUnit;
    private String targetDepartment;
    private String targetDivision;
    private String targetUnit;
    private String implementationStatus;
    private String workflowStatus;
    private String validationStatus;
    private String status;
    private LocalDate deadline;
    private LocalDate actualImplementationDate;
    private String uploadedByEmail;
    private String validatedByEmail;
    private LocalDateTime uploadedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private List<String> activities;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getRecommendationNumber() { return recommendationNumber; }
    public void setRecommendationNumber(String recommendationNumber) { this.recommendationNumber = recommendationNumber; }

    public String getAuditEngagementTitle() { return auditEngagementTitle; }
    public void setAuditEngagementTitle(String auditEngagementTitle) { this.auditEngagementTitle = auditEngagementTitle; }

    public String getReportTitle() { return reportTitle; }
    public void setReportTitle(String reportTitle) { this.reportTitle = reportTitle; }

    public String getFindingTitle() { return findingTitle; }
    public void setFindingTitle(String findingTitle) { this.findingTitle = findingTitle; }

    public String getRecommendation() { return recommendation; }
    public void setRecommendation(String recommendation) { this.recommendation = recommendation; }

    public String getRecommendationType() { return recommendationType; }
    public void setRecommendationType(String recommendationType) { this.recommendationType = recommendationType; }

    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }

    public String getResponsibleDepartment() { return responsibleDepartment; }
    public void setResponsibleDepartment(String responsibleDepartment) { this.responsibleDepartment = responsibleDepartment; }

    public String getResponsibleDivision() { return responsibleDivision; }
    public void setResponsibleDivision(String responsibleDivision) { this.responsibleDivision = responsibleDivision; }

    public String getResponsibleUnit() { return responsibleUnit; }
    public void setResponsibleUnit(String responsibleUnit) { this.responsibleUnit = responsibleUnit; }

    public String getTargetDepartment() { return targetDepartment; }
    public void setTargetDepartment(String targetDepartment) { this.targetDepartment = targetDepartment; }

    public String getTargetDivision() { return targetDivision; }
    public void setTargetDivision(String targetDivision) { this.targetDivision = targetDivision; }

    public String getTargetUnit() { return targetUnit; }
    public void setTargetUnit(String targetUnit) { this.targetUnit = targetUnit; }

    public String getImplementationStatus() { return implementationStatus; }
    public void setImplementationStatus(String implementationStatus) { this.implementationStatus = implementationStatus; }

    public String getWorkflowStatus() { return workflowStatus; }
    public void setWorkflowStatus(String workflowStatus) { this.workflowStatus = workflowStatus; }

    public String getValidationStatus() { return validationStatus; }
    public void setValidationStatus(String validationStatus) { this.validationStatus = validationStatus; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public LocalDate getDeadline() { return deadline; }
    public void setDeadline(LocalDate deadline) { this.deadline = deadline; }

    public LocalDate getActualImplementationDate() { return actualImplementationDate; }
    public void setActualImplementationDate(LocalDate actualImplementationDate) { this.actualImplementationDate = actualImplementationDate; }

    public String getUploadedByEmail() { return uploadedByEmail; }
    public void setUploadedByEmail(String uploadedByEmail) { this.uploadedByEmail = uploadedByEmail; }

    public String getValidatedByEmail() { return validatedByEmail; }
    public void setValidatedByEmail(String validatedByEmail) { this.validatedByEmail = validatedByEmail; }

    public LocalDateTime getUploadedAt() { return uploadedAt; }
    public void setUploadedAt(LocalDateTime uploadedAt) { this.uploadedAt = uploadedAt; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }

    public List<String> getActivities() { return activities; }
    public void setActivities(List<String> activities) { this.activities = activities; }
}