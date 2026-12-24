package com.rra.audit.service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import com.rra.audit.dto.AuditRecommendationResponse;
import com.rra.audit.dto.InternalAuditDispatchRequest;
import com.rra.audit.dto.ReassignRecommendationRequest;
import com.rra.audit.dto.WorkflowUpdateRequest;
import com.rra.audit.client.UserClient;
import com.rra.audit.exception.BusinessRuleException;
import com.rra.audit.exception.ResourceNotFoundException;
import com.rra.audit.model.AuditRecommendation;
import com.rra.audit.model.AuditRecommendationChangeLog;
import com.rra.audit.model.Role;
import com.rra.audit.model.UserInfo;
import com.rra.audit.repository.AuditRecommendationRepository;
import com.rra.audit.util.PermissionUtil;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class AuditRecommendationWorkflowService {

    private final AuditRecommendationRepository auditRecommendationRepository;
    private final CurrentUserContext currentUserContext;
    private final RecommendationNotificationService notificationService;
    private final AuditRecommendationChangeLogService changeLogService;
    private final AuditRecommendationEntityMapper entityMapper;
    private final AuditLogService auditLogService;
    private final UserClient userClient;

    public AuditRecommendationWorkflowService(AuditRecommendationRepository auditRecommendationRepository,
                                              CurrentUserContext currentUserContext,
                                              RecommendationNotificationService notificationService,
                                              AuditRecommendationChangeLogService changeLogService,
                                              AuditRecommendationEntityMapper entityMapper,
                                              AuditLogService auditLogService,
                                              UserClient userClient) {
        this.auditRecommendationRepository = auditRecommendationRepository;
        this.currentUserContext = currentUserContext;
        this.notificationService = notificationService;
        this.changeLogService = changeLogService;
        this.entityMapper = entityMapper;
        this.auditLogService = auditLogService;
        this.userClient = userClient;
    }

    public AuditRecommendationResponse dispatchToDepartment(Long id, InternalAuditDispatchRequest request,
                                                             String userEmail, String authToken) {
        AuditRecommendation recommendation = auditRecommendationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Recommendation not found with id: " + id));
        UserInfo user = currentUserContext.requireUser(userEmail, authToken);

        if (!PermissionUtil.isDirectorForRec(user, recommendation)) {
            throw new BusinessRuleException("Only the responsible director can dispatch this recommendation to the department.");
        }
        if (recommendation.getWorkflowStatus() != AuditRecommendation.WorkflowStatus.PENDING_DISPATCH) {
            throw new BusinessRuleException("Only recommendations pending dispatch can be dispatched to the department.");
        }
        if (recommendation.getResponsibleDepartment() == null || recommendation.getResponsibleDepartment().isBlank()) {
            throw new BusinessRuleException("A responsible department must be set before dispatching.");
        }
        if (request == null || request.getFocalPersonEmail() == null || request.getFocalPersonEmail().isBlank()) {
            throw new BusinessRuleException("A department focal person must be selected before dispatching.");
        }
        UserInfo focal = currentUserContext.requireUser(request.getFocalPersonEmail().trim(), authToken);
        validateAuditee(focal, recommendation.getResponsibleDepartment());

        AuditRecommendation.WorkflowStatus old = recommendation.getWorkflowStatus();
        recommendation.setWorkflowStatus(AuditRecommendation.WorkflowStatus.ASSIGNED_TO_FOCAL_PERSON);
        recommendation.setAssignedFocalPerson(focal.getEmail());
        recommendation.setAssignedAuditeeIds(focal.getUserId());
        recommendation.setAssignedImplementingStaff(focal.getEmail());
        if (request.getComment() != null && !request.getComment().isBlank()) {
            recommendation.setDirectorComment(request.getComment().trim());
        }
        recommendation.setDispatchedAt(LocalDateTime.now());
        recommendation = auditRecommendationRepository.save(recommendation);

        changeLogService.logChange(recommendation, user,
                AuditRecommendationChangeLog.ChangeType.WORKFLOW_STATUS_CHANGED,
                old.name(), recommendation.getWorkflowStatus().name(), "workflowStatus",
                "Dispatched directly to department focal person " + focal.getEmail());

        notificationService.notifyFocalPersonOfDispatch(recommendation, focal.getEmail(), authToken);
        notificationService.notifyResponsibleAuditorOfDispatch(recommendation, authToken);
        return entityMapper.mapToResponse(recommendation);
    }

    public AuditRecommendationResponse internalAuditDirectorDispatch(
            Long id, InternalAuditDispatchRequest request, String userEmail, String authToken) {

        AuditRecommendation recommendation = auditRecommendationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Recommendation not found with id: " + id));
        UserInfo user = currentUserContext.requireUser(userEmail, authToken);

        boolean delegatedDispatch = userClient.hasDelegatedAuthority(user.getEmail(), "IA_DISPATCH", authToken);
        if (!PermissionUtil.isInternalAuditDirector(user) && !delegatedDispatch) {
            throw new BusinessRuleException("Only the Internal Audit Director can review and dispatch routed recommendations.");
        }
        if (recommendation.getWorkflowStatus() != AuditRecommendation.WorkflowStatus.FORWARDED_TO_INTERNAL_AUDIT) {
            throw new BusinessRuleException("Only recommendations awaiting Internal Audit review can be dispatched (current status: "
                    + (recommendation.getWorkflowStatus() != null ? recommendation.getWorkflowStatus().name() : "UNKNOWN") + ").");
        }
        if (!PermissionUtil.isInternalAuditRecommendation(recommendation)) {
            throw new BusinessRuleException("The Internal Audit Director can only dispatch Internal Audit (IA/EA) recommendations.");
        }

        String finalDepartment = !entityMapper.isBlank(recommendation.getResponsibleDepartment())
                ? recommendation.getResponsibleDepartment().trim() : recommendation.getTargetDepartment();
        String finalDivision = recommendation.getResponsibleDivision() != null
                ? recommendation.getResponsibleDivision() : recommendation.getTargetDivision();
        String finalUnit = recommendation.getResponsibleUnit() != null
                ? recommendation.getResponsibleUnit() : recommendation.getTargetUnit();

        if (entityMapper.isBlank(finalDepartment)) {
            throw new BusinessRuleException("A target department must be specified before dispatch.");
        }
        recommendation.setResponsibleDepartment(finalDepartment);
        recommendation.setResponsibleDivision(finalDivision);
        recommendation.setResponsibleUnit(finalUnit);
        recommendation.setTargetDepartment(finalDepartment);
        recommendation.setTargetDivision(finalDivision);
        recommendation.setTargetUnit(finalUnit);

        String focalEmail = request != null ? request.getFocalPersonEmail() : null;
        if (focalEmail == null || focalEmail.isBlank()) {
            throw new BusinessRuleException("A department focal person must be selected before dispatching.");
        }
        UserInfo focal = currentUserContext.requireUser(focalEmail.trim(), authToken);
        validateAuditee(focal, finalDepartment);
        recommendation.setAssignedFocalPerson(focal.getEmail());
        recommendation.setAssignedAuditeeIds(focal.getUserId());
        recommendation.setAssignedImplementingStaff(focal.getEmail());

        if (request != null && !entityMapper.isBlank(request.getComment())) {
            recommendation.setDirectorComment(request.getComment());
        }

        AuditRecommendation.WorkflowStatus old = recommendation.getWorkflowStatus();
        recommendation.setWorkflowStatus(AuditRecommendation.WorkflowStatus.ASSIGNED_TO_FOCAL_PERSON);
        recommendation.setDispatchedAt(LocalDateTime.now());
        recommendation = auditRecommendationRepository.save(recommendation);

        changeLogService.logChange(recommendation, user,
                AuditRecommendationChangeLog.ChangeType.WORKFLOW_STATUS_CHANGED,
                old != null ? old.name() : null, recommendation.getWorkflowStatus().name(), "workflowStatus",
                "Dispatched by Internal Audit Director to focal person " + focalEmail.trim());
        notificationService.notifyFocalPersonOfDispatch(recommendation, focalEmail.trim(), authToken);
        notificationService.notifyResponsibleAuditorOfDispatch(recommendation, authToken);
        return entityMapper.mapToResponse(recommendation);
    }

    public AuditRecommendationResponse reassignRecommendation(Long id, ReassignRecommendationRequest request,
                                                              String userEmail, String authToken) {
        AuditRecommendation original = auditRecommendationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Recommendation not found with id: " + id));
        UserInfo user = currentUserContext.requireUser(userEmail, authToken);

        if (!PermissionUtil.isAuditorForRec(user, original) && !PermissionUtil.isDirectorForRec(user, original)) {
            throw new BusinessRuleException("Only the responsible auditor or director can reassign this recommendation.");
        }
        if (original.getWorkflowStatus() != AuditRecommendation.WorkflowStatus.VALIDATED_BY_DIRECTOR) {
            throw new BusinessRuleException("Only director-validated recommendations can be reassigned to another department.");
        }
        if (original.getValidationStatus() == AuditRecommendation.ValidationStatus.BEYOND_RRA_MANAGEMENT_CONTROL) {
            throw new BusinessRuleException("Recommendations beyond RRA management control cannot be reassigned.");
        }

        String targetDepartment = request.getTargetDepartment();
        if (targetDepartment == null || targetDepartment.trim().isEmpty()) {
            throw new BusinessRuleException("A target department is required for reassignment.");
        }
        targetDepartment = targetDepartment.trim();
        if (original.getResponsibleDepartment() != null
                && targetDepartment.equalsIgnoreCase(original.getResponsibleDepartment())) {
            throw new BusinessRuleException("The recommendation is already assigned to the selected department.");
        }

        AuditRecommendation clone = new AuditRecommendation();
        clone.setParentRecommendationId(original.getId());
        clone.setRecommendationNumber(nextReassignmentNumber(original.getRecommendationNumber()));
        clone.setAuditTeam(original.getAuditTeam());
        clone.setAuditType(original.getAuditType());
        clone.setAuditEngagementTitle(original.getAuditEngagementTitle());
        clone.setReportTitle(original.getReportTitle());
        clone.setReportScope(original.getReportScope());
        clone.setFindingTitle(original.getFindingTitle());
        clone.setFindingDescription(original.getFindingDescription());
        clone.setDescription(original.getDescription());
        clone.setRecommendation(original.getRecommendation());
        clone.setRecommendationDetail(original.getRecommendationDetail());
        clone.setRecommendationType(original.getRecommendationType());
        clone.setCategory(original.getCategory());
        clone.setCorrectiveActions(original.getCorrectiveActions());
        clone.setImplementationTimeline(original.getImplementationTimeline());
        clone.setDeadline(original.getDeadline());
        clone.setInitialDeadline(original.getInitialDeadline());
        clone.setResponsibleDepartment(targetDepartment);
        clone.setTargetDepartment(targetDepartment);
        clone.setResponsibleDivision(original.getResponsibleDivision());
        clone.setResponsibleUnit(original.getResponsibleUnit());
        clone.setResponsibleStaff(original.getResponsibleStaff());
        clone.setAuditorFollowUp(original.getAuditorFollowUp());
        clone.setValidationAuditor(original.getValidationAuditor());
        clone.setActivities(original.getActivities() != null
                ? new ArrayList<>(original.getActivities()) : new ArrayList<>());
        clone.setUploadedByUserEmail(original.getUploadedByUserEmail());
        clone.setUploadedAt(original.getUploadedAt());

        clone.setWorkflowStatus(AuditRecommendation.WorkflowStatus.ASSIGNED_TO_FOCAL_PERSON);
        clone.setImplementationStatus(AuditRecommendation.ImplementationStatus.PENDING);
        clone.setDispatchedAt(LocalDateTime.now());
        clone.setStatus("OPEN");
        clone.setValidationStatus(null);
        clone.setValidatedByUserEmail(null);
        clone.setValidatedAt(null);
        clone.setSubmittedAt(null);
        clone.setActualImplementationDate(null);
        clone.setImplementationStatusJustification(null);
        clone.setDirectorComment(null);
        clone.setAuditorReturnComment(null);

        clone = auditRecommendationRepository.save(clone);

        String reason = request.getReason() != null ? request.getReason().trim() : "";
        changeLogService.logChange(original, user, AuditRecommendationChangeLog.ChangeType.REASSIGNED,
                original.getResponsibleDepartment(), targetDepartment, "responsibleDepartment", reason);
        changeLogService.logChange(clone, user, AuditRecommendationChangeLog.ChangeType.REASSIGNED,
                original.getResponsibleDepartment(), targetDepartment, "responsibleDepartment", reason);

        notificationService.notifyDepartmentOfDispatch(clone, authToken);
        notificationService.notifyResponsibleAuditorOfDispatch(clone, authToken);
        return entityMapper.mapToResponse(clone);
    }

    public AuditRecommendationResponse updateWorkflowStatus(Long id, WorkflowUpdateRequest request,
                                                            String userEmail, String authToken) {
        AuditRecommendation recommendation = auditRecommendationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Recommendation not found with id: " + id));
        UserInfo user = currentUserContext.requireUser(userEmail, authToken);

        if (!PermissionUtil.canViewRecommendation(user, recommendation)) {
            throw new BusinessRuleException("You do not have permission to update workflow status for this recommendation");
        }
        boolean canEdit = PermissionUtil.canUploadOrEditRecommendations(user);
        boolean canValidate = PermissionUtil.canValidateRecommendations(user);
        if (!canEdit && !canValidate) {
            throw new BusinessRuleException("You do not have permission to update workflow status");
        }
        if (request.getValidationStatus() != null && !PermissionUtil.isDirectorForRec(user, recommendation)) {
            throw new BusinessRuleException("Only the responsible director or team leader can set the final validation status.");
        }

        if (request.getValidationStatus() != null) {
            recommendation.setValidationStatus(entityMapper.convertValidationStatus(request.getValidationStatus()));
        }
        if (request.getFocalPerson() != null) {
            recommendation.setAssignedFocalPerson(request.getFocalPerson());
        }
        if (request.getImplementingStaff() != null) {
            recommendation.setAssignedImplementingStaff(request.getImplementingStaff());
        }
        if (request.getValidationAuditor() != null) {
            recommendation.setValidationAuditor(request.getValidationAuditor());
        }

        AuditRecommendation.WorkflowStatus oldWorkflowStatus = recommendation.getWorkflowStatus();
        if (request.getWorkflowStatus() != null) {
            AuditRecommendation.WorkflowStatus newStatus = entityMapper.convertWorkflowStatus(request.getWorkflowStatus());

            if (newStatus == AuditRecommendation.WorkflowStatus.SUBMITTED_FOR_VALIDATION) {
                validateBeforeSubmission(recommendation);
            }

            if (newStatus == AuditRecommendation.WorkflowStatus.VALIDATED_BY_DIRECTOR) {
                boolean validPrevious = oldWorkflowStatus == AuditRecommendation.WorkflowStatus.AUDITOR_VALIDATED;
                if (!validPrevious) {
                    throw new BusinessRuleException("Final validation is only allowed after the responsible auditor validates the department response.");
                }
                if (!PermissionUtil.isDirectorForRec(user, recommendation)) {
                    throw new BusinessRuleException("Only the responsible director can give final validation for this recommendation's track.");
                }
            }

            if (newStatus == AuditRecommendation.WorkflowStatus.RETURNED_TO_AUDITOR) {
                if (oldWorkflowStatus != AuditRecommendation.WorkflowStatus.PENDING_DISPATCH
                        && oldWorkflowStatus != AuditRecommendation.WorkflowStatus.FORWARDED_TO_INTERNAL_AUDIT
                        && oldWorkflowStatus != AuditRecommendation.WorkflowStatus.PROPOSED_TO_DIRECTOR
                        && oldWorkflowStatus != AuditRecommendation.WorkflowStatus.SUBMITTED_FOR_VALIDATION
                        && oldWorkflowStatus != AuditRecommendation.WorkflowStatus.AUDITOR_VALIDATED) {
                    throw new BusinessRuleException("A recommendation can only be returned to the auditor while it is awaiting dispatch, director review, or director validation.");
                }
                if (!PermissionUtil.isDirectorForRec(user, recommendation)) {
                    throw new BusinessRuleException("Only the responsible director or team leader can return this recommendation to the auditor.");
                }
            }

            recommendation.setWorkflowStatus(newStatus);
        }

        if (request.getComment() != null && !request.getComment().isBlank()) {
            recommendation.setDirectorComment(request.getComment());
            if (recommendation.getWorkflowStatus() == AuditRecommendation.WorkflowStatus.RETURNED_BY_AUDITOR
                    || recommendation.getWorkflowStatus() == AuditRecommendation.WorkflowStatus.RETURNED_TO_FOCAL_PERSON) {
                recommendation.setAuditorReturnComment(request.getComment());
            }
        }
        if (recommendation.getWorkflowStatus() == AuditRecommendation.WorkflowStatus.VALIDATED_BY_DIRECTOR) {
            recommendation.setValidatedByUserEmail(user.getEmail());
        }

        if ((recommendation.getWorkflowStatus() == AuditRecommendation.WorkflowStatus.SUBMITTED_FOR_VALIDATION
                || recommendation.getWorkflowStatus() == AuditRecommendation.WorkflowStatus.PROPOSED_TO_DIRECTOR)
                && recommendation.getWorkflowStatus() != oldWorkflowStatus) {
            recommendation.setSubmittedAt(LocalDateTime.now());
        }
        if (recommendation.getWorkflowStatus() == AuditRecommendation.WorkflowStatus.VALIDATED_BY_DIRECTOR
                && recommendation.getWorkflowStatus() != oldWorkflowStatus) {
            recommendation.setValidatedAt(LocalDateTime.now());
        }

        recommendation = auditRecommendationRepository.save(recommendation);

        if (request.getWorkflowStatus() != null && recommendation.getWorkflowStatus() != oldWorkflowStatus) {
            AuditRecommendation.WorkflowStatus newStatus = recommendation.getWorkflowStatus();
            if (PermissionUtil.VALIDATION_OWNER_NOTIFY_STATUSES.contains(newStatus)) {
                notificationService.notifyOwnerOfValidation(recommendation, authToken);
            }
            if (newStatus == AuditRecommendation.WorkflowStatus.SUBMITTED_FOR_VALIDATION) {
                notificationService.notifyRecommendationSubmitted(recommendation, authToken);
            } else if (newStatus == AuditRecommendation.WorkflowStatus.VALIDATED_BY_DIRECTOR) {
                notificationService.notifyRecommendationValidated(recommendation, authToken);
            } else if (newStatus == AuditRecommendation.WorkflowStatus.RETURNED_TO_AUDITOR) {
                notificationService.notifyRecommendationReturnedToAuditor(recommendation, authToken);
            } else if (newStatus == AuditRecommendation.WorkflowStatus.RETURNED_BY_AUDITOR
                    || newStatus == AuditRecommendation.WorkflowStatus.RETURNED_TO_FOCAL_PERSON) {
                notificationService.notifyDepartmentOfReturn(recommendation,
                        request.getComment() != null ? request.getComment() : "", authToken);
            }

            changeLogService.logChange(recommendation, user,
                    AuditRecommendationChangeLog.ChangeType.WORKFLOW_STATUS_CHANGED,
                    oldWorkflowStatus != null ? oldWorkflowStatus.name() : null,
                    recommendation.getWorkflowStatus() != null ? recommendation.getWorkflowStatus().name() : null,
                    "workflowStatus", request.getComment());
                    auditLogService.log(user.getEmail(), "WORKFLOW_STATUS_CHANGED",
                        "/api/audit-recommendations/" + id + "/workflow", "PUT", null, null,
                        200, oldWorkflowStatus + " -> " + recommendation.getWorkflowStatus(), null);
        }

        return entityMapper.mapToResponse(recommendation);
    }

    // ------------------------------------------------------------------
    // Internal helpers
    // ------------------------------------------------------------------

    private void validateAuditee(UserInfo auditee, String responsibleDepartment) {
        if (auditee.getRole() != Role.DEPARTMENTAL_STAFF) {
            throw new BusinessRuleException("Selected user '" + auditee.getEmail() + "' is not an auditee (departmental staff).");
        }
        if (!PermissionUtil.isSameDepartment(auditee, responsibleDepartment)) {
            throw new BusinessRuleException("Selected auditee '" + auditee.getEmail() + "' does not belong to the responsible department.");
        }
    }

    private void validateBeforeSubmission(AuditRecommendation recommendation) {
        if (entityMapper.isBlank(recommendation.getAuditTeam())
                || entityMapper.isBlank(recommendation.getAuditType())
                || entityMapper.isBlank(recommendation.getReportTitle())
                || entityMapper.isBlank(recommendation.getFindingTitle())
                || entityMapper.isBlank(recommendation.getDescription())
                || entityMapper.isBlank(recommendation.getRecommendation())
                || recommendation.getRecommendationType() == null
                || entityMapper.isBlank(recommendation.getResponsibleDepartment())) {
            throw new BusinessRuleException("Please fill all required fields before submitting the recommendation for validation");
        }
    }

    private String nextReassignmentNumber(String base) {
        int suffix = 2;
        String candidate;
        do {
            candidate = base + "-" + suffix;
            suffix++;
        } while (auditRecommendationRepository.findByRecommendationNumber(candidate).isPresent());
        return candidate;
    }
}
