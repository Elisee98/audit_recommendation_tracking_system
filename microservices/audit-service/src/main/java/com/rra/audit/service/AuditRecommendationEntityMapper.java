package com.rra.audit.service;

import com.rra.audit.dto.AuditRecommendationRequest;
import com.rra.audit.dto.AuditRecommendationResponse;
import com.rra.audit.exception.BusinessRuleException;
import com.rra.audit.model.AuditRecommendation;
import com.rra.audit.model.Department;
import com.rra.audit.repository.DepartmentRepository;
import org.springframework.stereotype.Component;

/**
 * Maps between {@link AuditRecommendationRequest}/{@link AuditRecommendation}/
 * {@link AuditRecommendationResponse}. Ported from the monolith
 * {@code AuditRecommendationEntityMapper} without the Lombok builder.
 */
@Component
public class AuditRecommendationEntityMapper {

    private final DepartmentRepository departmentRepository;

    public AuditRecommendationEntityMapper(DepartmentRepository departmentRepository) {
        this.departmentRepository = departmentRepository;
    }

    public AuditRecommendation mapToEntity(AuditRecommendationRequest request) {
        AuditRecommendation recommendation = new AuditRecommendation();

        recommendation.setAuditTeam(request.getAuditTeam());
        recommendation.setAuditType(request.getAuditType());
        recommendation.setAuditEngagementTitle(request.getAuditEngagementTitle());
        recommendation.setReportTitle(request.getReportTitle());
        recommendation.setReportScope(request.getReportScope());

        recommendation.setFindingTitle(request.getFindingTitle());
        recommendation.setFindingDescription(request.getDescription());
        recommendation.setDescription(request.getDescription());
        recommendation.setRecommendation(request.getRecommendation());
        recommendation.setRecommendationDetail(request.getRecommendationDetail());
        recommendation.setRecommendationType(
                AuditRecommendation.RecommendationType.fromString(request.getRecommendationType()));

        String category = request.getCategory();
        recommendation.setCategory(isBlank(category) ? "INTERNAL_AUDIT" : normalizeCategory(category));

        recommendation.setStatus(normalizeStatus(null));

        recommendation.setCorrectiveActions(request.getCorrectiveActions());
        recommendation.setImplementationTimeline(request.getImplementationTimeline());
        recommendation.setDeadline(request.getDeadline());
        recommendation.setInitialDeadline(request.getInitialDeadline() != null
                ? request.getInitialDeadline() : request.getDeadline());
        recommendation.setActualImplementationDate(request.getActualImplementationDate());
        recommendation.setResponsibleDepartment(request.getResponsibleDepartment());
        recommendation.setResponsibleDivision(request.getResponsibleDivision());
        recommendation.setResponsibleUnit(request.getResponsibleUnit());
        recommendation.setTargetDepartment(request.getTargetDepartment());
        recommendation.setTargetDivision(request.getTargetDivision());
        recommendation.setTargetUnit(request.getTargetUnit());
        recommendation.setResponsibleStaff(request.getResponsibleStaff());

        if (request.getImplementationStatus() != null) {
            recommendation.setImplementationStatus(convertImplementationStatus(request.getImplementationStatus()));
        }
        recommendation.setImplementationStatusJustification(request.getImplementationStatusJustification());
        recommendation.setAuditorFollowUp(request.getAuditorFollowUp());

        if (request.getActivities() != null) {
            recommendation.setActivities(request.getActivities());
        }

        if (request.getAssignedAuditorEmails() != null && !request.getAssignedAuditorEmails().isBlank()) {
            recommendation.setAssignedAuditorEmails(request.getAssignedAuditorEmails());
        }

        recommendation.setAssignedFocalPerson(request.getFocalPerson());
        recommendation.setAssignedImplementingStaff(request.getImplementingStaff());
        recommendation.setValidationAuditor(request.getValidationAuditor());

        if (request.getWorkflowStatus() != null) {
            recommendation.setWorkflowStatus(convertWorkflowStatus(request.getWorkflowStatus()));
        }
        if (request.getValidationStatus() != null) {
            recommendation.setValidationStatus(convertValidationStatus(request.getValidationStatus()));
        }

        return recommendation;
    }

    public void updateEntityFromRequest(AuditRecommendation recommendation, AuditRecommendationRequest request) {
        if (request.getAuditTeam() != null) recommendation.setAuditTeam(request.getAuditTeam());
        if (request.getAuditType() != null) recommendation.setAuditType(request.getAuditType());
        if (request.getAuditEngagementTitle() != null) recommendation.setAuditEngagementTitle(request.getAuditEngagementTitle());
        if (request.getReportTitle() != null) recommendation.setReportTitle(request.getReportTitle());
        if (request.getReportScope() != null) recommendation.setReportScope(request.getReportScope());

        if (request.getFindingTitle() != null) recommendation.setFindingTitle(request.getFindingTitle());
        if (request.getDescription() != null) {
            recommendation.setFindingDescription(request.getDescription());
            recommendation.setDescription(request.getDescription());
        }
        if (request.getRecommendation() != null) recommendation.setRecommendation(request.getRecommendation());
        if (request.getRecommendationDetail() != null) recommendation.setRecommendationDetail(request.getRecommendationDetail());
        if (request.getRecommendationType() != null) {
            recommendation.setRecommendationType(
                    AuditRecommendation.RecommendationType.fromString(request.getRecommendationType()));
        }
        if (request.getCategory() != null && !request.getCategory().trim().isEmpty()) {
            recommendation.setCategory(normalizeCategory(request.getCategory()));
        }

        if (request.getCorrectiveActions() != null) recommendation.setCorrectiveActions(request.getCorrectiveActions());
        if (request.getImplementationTimeline() != null) recommendation.setImplementationTimeline(request.getImplementationTimeline());
        if (request.getDeadline() != null) recommendation.setDeadline(request.getDeadline());
        if (request.getInitialDeadline() != null) recommendation.setInitialDeadline(request.getInitialDeadline());
        if (request.getActualImplementationDate() != null) recommendation.setActualImplementationDate(request.getActualImplementationDate());
        if (request.getResponsibleDepartment() != null) recommendation.setResponsibleDepartment(request.getResponsibleDepartment());
        if (request.getResponsibleDivision() != null) recommendation.setResponsibleDivision(request.getResponsibleDivision());
        if (request.getResponsibleUnit() != null) recommendation.setResponsibleUnit(request.getResponsibleUnit());
        if (request.getTargetDepartment() != null) recommendation.setTargetDepartment(request.getTargetDepartment());
        if (request.getTargetDivision() != null) recommendation.setTargetDivision(request.getTargetDivision());
        if (request.getTargetUnit() != null) recommendation.setTargetUnit(request.getTargetUnit());
        if (request.getResponsibleStaff() != null) recommendation.setResponsibleStaff(request.getResponsibleStaff());
        if (request.getImplementationStatus() != null) {
            recommendation.setImplementationStatus(convertImplementationStatus(request.getImplementationStatus()));
        }
        if (request.getImplementationStatusJustification() != null) {
            recommendation.setImplementationStatusJustification(request.getImplementationStatusJustification());
        }
        if (request.getAuditorFollowUp() != null) recommendation.setAuditorFollowUp(request.getAuditorFollowUp());

        if (request.getActivities() != null) recommendation.setActivities(request.getActivities());

        if (request.getFocalPerson() != null) recommendation.setAssignedFocalPerson(request.getFocalPerson());
        if (request.getImplementingStaff() != null) recommendation.setAssignedImplementingStaff(request.getImplementingStaff());
        if (request.getValidationAuditor() != null) recommendation.setValidationAuditor(request.getValidationAuditor());

        if (request.getAssignedAuditorEmails() != null && !request.getAssignedAuditorEmails().isBlank()) {
            recommendation.setAssignedAuditorEmails(request.getAssignedAuditorEmails());
        }

        if (request.getWorkflowStatus() != null) {
            recommendation.setWorkflowStatus(convertWorkflowStatus(request.getWorkflowStatus()));
        }
        if (request.getValidationStatus() != null) {
            recommendation.setValidationStatus(convertValidationStatus(request.getValidationStatus()));
        }
    }

    public AuditRecommendationResponse mapToResponse(AuditRecommendation recommendation) {
        AuditRecommendationResponse res = new AuditRecommendationResponse();
        res.setId(recommendation.getId());
        res.setRecommendationNumber(recommendation.getRecommendationNumber());
        res.setParentRecommendationId(recommendation.getParentRecommendationId());
        res.setAuditTeam(recommendation.getAuditTeam());
        res.setAuditType(recommendation.getAuditType());
        res.setAuditEngagementTitle(recommendation.getAuditEngagementTitle());
        res.setReportTitle(recommendation.getReportTitle());
        res.setReportScope(recommendation.getReportScope());
        res.setFindingTitle(recommendation.getFindingTitle());
        res.setDescription(recommendation.getFindingDescription() != null
                ? recommendation.getFindingDescription() : recommendation.getDescription());
        res.setRecommendation(recommendation.getRecommendation());
        res.setRecommendationDetail(recommendation.getRecommendationDetail());
        res.setRecommendationType(recommendation.getRecommendationType() != null
                ? recommendation.getRecommendationType().name() : null);
        res.setCategory(recommendation.getCategory());
        res.setCorrectiveActions(recommendation.getCorrectiveActions());
        res.setImplementationTimeline(recommendation.getImplementationTimeline());
        res.setDeadline(recommendation.getDeadline());
        res.setInitialDeadline(recommendation.getInitialDeadline());
        res.setActualImplementationDate(recommendation.getActualImplementationDate());
        res.setResponsibleDepartment(recommendation.getResponsibleDepartment());
        res.setResponsibleDivision(recommendation.getResponsibleDivision());
        res.setResponsibleUnit(recommendation.getResponsibleUnit());
        res.setTargetDepartment(recommendation.getTargetDepartment());
        res.setTargetDivision(recommendation.getTargetDivision());
        res.setTargetUnit(recommendation.getTargetUnit());
        res.setResponsibleStaff(recommendation.getResponsibleStaff());
        res.setImplementationStatus(recommendation.getImplementationStatus() != null
                ? recommendation.getImplementationStatus().name() : null);
        res.setImplementationStatusJustification(recommendation.getImplementationStatusJustification());
        res.setAuditorFollowUp(recommendation.getAuditorFollowUp());
        res.setActivities(recommendation.getActivities());
        res.setAssignedFocalPerson(recommendation.getAssignedFocalPerson());
        res.setAssignedImplementingStaff(recommendation.getAssignedImplementingStaff());
        res.setAssignedAuditeeIds(recommendation.getAssignedAuditeeIds());
        res.setAssignedAuditorEmails(recommendation.getAssignedAuditorEmails());
        res.setValidationAuditor(recommendation.getValidationAuditor());
        res.setWorkflowStatus(recommendation.getWorkflowStatus() != null
                ? recommendation.getWorkflowStatus().name() : null);
        res.setValidationStatus(recommendation.getValidationStatus() != null
                ? recommendation.getValidationStatus().name() : null);
        res.setDirectorComment(recommendation.getDirectorComment());
        res.setAuditorReturnComment(recommendation.getAuditorReturnComment());
        res.setStatus(recommendation.getStatus());
        res.setUploadedByEmail(recommendation.getUploadedByUserEmail());
        res.setValidatedByEmail(recommendation.getValidatedByUserEmail());
        res.setUploadedAt(recommendation.getUploadedAt());
        res.setSubmittedAt(recommendation.getSubmittedAt());
        res.setDispatchedAt(recommendation.getDispatchedAt());
        res.setValidatedAt(recommendation.getValidatedAt());
        res.setCreatedAt(recommendation.getCreatedAt());
        res.setUpdatedAt(recommendation.getUpdatedAt());
        return res;
    }

    public boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }

    public AuditRecommendation.WorkflowStatus convertWorkflowStatus(String status) {
        if (status == null) return AuditRecommendation.WorkflowStatus.DRAFT;
        String normalized = status.replace(" ", "_").toUpperCase();
        if ("SENT_TO_DIRECTOR".equals(normalized)) {
            return AuditRecommendation.WorkflowStatus.PROPOSED_TO_DIRECTOR;
        }
        try {
            return AuditRecommendation.WorkflowStatus.valueOf(normalized);
        } catch (IllegalArgumentException e) {
            switch (status.toLowerCase()) {
                case "draft": return AuditRecommendation.WorkflowStatus.DRAFT;
                case "pending dispatch": return AuditRecommendation.WorkflowStatus.PENDING_DISPATCH;
                case "forwarded to internal audit":
                case "forwarded to internal audit review":
                case "internal audit review": return AuditRecommendation.WorkflowStatus.FORWARDED_TO_INTERNAL_AUDIT;
                case "assigned to focal person": return AuditRecommendation.WorkflowStatus.ASSIGNED_TO_FOCAL_PERSON;
                case "assigned to staff": return AuditRecommendation.WorkflowStatus.ASSIGNED_TO_STAFF;
                case "returned to focal person": return AuditRecommendation.WorkflowStatus.RETURNED_TO_FOCAL_PERSON;
                case "submitted for validation": return AuditRecommendation.WorkflowStatus.SUBMITTED_FOR_VALIDATION;
                case "returned by auditor": return AuditRecommendation.WorkflowStatus.RETURNED_BY_AUDITOR;
                case "returned to auditor": return AuditRecommendation.WorkflowStatus.RETURNED_TO_AUDITOR;
                case "sent to director":
                case "proposed to director": return AuditRecommendation.WorkflowStatus.PROPOSED_TO_DIRECTOR;
                case "validated by director": return AuditRecommendation.WorkflowStatus.VALIDATED_BY_DIRECTOR;
                default: return AuditRecommendation.WorkflowStatus.DRAFT;
            }
        }
    }

    public AuditRecommendation.ValidationStatus convertValidationStatus(String status) {
        if (status == null) return null;
        String normalized = status.replace(" ", "_").toUpperCase();
        try {
            return AuditRecommendation.ValidationStatus.valueOf(normalized);
        } catch (IllegalArgumentException e) {
            switch (status.toLowerCase()) {
                case "fully implemented": return AuditRecommendation.ValidationStatus.FULLY_IMPLEMENTED;
                case "partially implemented": return AuditRecommendation.ValidationStatus.PARTIALLY_IMPLEMENTED;
                case "not implemented": return AuditRecommendation.ValidationStatus.NOT_IMPLEMENTED;
                case "not applicable": return AuditRecommendation.ValidationStatus.NOT_APPLICABLE;
                case "beyond rra management control": return AuditRecommendation.ValidationStatus.BEYOND_RRA_MANAGEMENT_CONTROL;
                default: return null;
            }
        }
    }

    public AuditRecommendation.ImplementationStatus convertImplementationStatus(String status) {
        if (status == null) return AuditRecommendation.ImplementationStatus.PENDING;
        String normalized = status.replace(" ", "_").toUpperCase();
        try {
            return AuditRecommendation.ImplementationStatus.valueOf(normalized);
        } catch (IllegalArgumentException e) {
            switch (status.toLowerCase()) {
                case "pending": return AuditRecommendation.ImplementationStatus.PENDING;
                case "in progress": return AuditRecommendation.ImplementationStatus.IN_PROGRESS;
                case "partially implemented": return AuditRecommendation.ImplementationStatus.PARTIALLY_IMPLEMENTED;
                case "fully implemented": return AuditRecommendation.ImplementationStatus.FULLY_IMPLEMENTED;
                case "not implemented": return AuditRecommendation.ImplementationStatus.NOT_IMPLEMENTED;
                case "not applicable": return AuditRecommendation.ImplementationStatus.NOT_APPLICABLE;
                case "beyond rra management control": return AuditRecommendation.ImplementationStatus.BEYOND_RRA_MANAGEMENT_CONTROL;
                default: return AuditRecommendation.ImplementationStatus.PENDING;
            }
        }
    }

    /**
     * Get or create a Department by name (used to keep the lookup table seeded).
     * Unlike the monolith, the recommendation does NOT hold a FK to this table.
     */
    public Department getOrCreateDepartment(String departmentName) {
        if (isBlank(departmentName)) {
            throw new BusinessRuleException("Department name cannot be null or empty");
        }
        return departmentRepository.findByName(departmentName.trim())
                .orElseGet(() -> {
                    Department newDepartment = new Department();
                    newDepartment.setName(departmentName.trim());
                    String code = departmentName.trim().toUpperCase()
                            .replaceAll("\\s+", "_")
                            .replaceAll("[^A-Z0-9_]", "");
                    String uniqueCode = code;
                    int counter = 1;
                    while (departmentRepository.existsByCode(uniqueCode)) {
                        uniqueCode = code + "_" + counter;
                        counter++;
                    }
                    newDepartment.setCode(uniqueCode);
                    return departmentRepository.save(newDepartment);
                });
    }

    private String normalizeCategory(String category) {
        if (category == null || category.trim().isEmpty()) {
            return "INTERNAL_AUDIT";
        }
        String normalized = category.trim().toUpperCase().replace(" ", "_");
        if (normalized.equals("INTERNAL_AUDIT") || normalized.equals("EXTERNAL_AUDIT")
                || normalized.equals("QMS_INTERNAL") || normalized.equals("QMS_EXTERNAL")) {
            return normalized;
        }
        switch (normalized) {
            case "INTERNAL":
            case "IA":
                return "INTERNAL_AUDIT";
            case "EXTERNAL":
            case "EA":
                return "EXTERNAL_AUDIT";
            case "QMS/IA":
            case "QMS_IA":
                return "QMS_INTERNAL";
            case "QMS/EA":
            case "QMS_EA":
                return "QMS_EXTERNAL";
            default:
                return "INTERNAL_AUDIT";
        }
    }

    private String normalizeStatus(String status) {
        if (status == null || status.trim().isEmpty()) {
            return "PENDING";
        }
        String normalized = status.trim().toUpperCase();
        switch (normalized) {
            case "PENDING":
            case "OPEN":
            case "CLOSED":
            case "RESOLVED":
            case "NEW":
            case "ACTIVE":
            case "INACTIVE":
                return normalized;
            default:
                return "PENDING";
        }
    }
}