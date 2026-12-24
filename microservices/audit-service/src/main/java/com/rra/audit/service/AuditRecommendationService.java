package com.rra.audit.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import com.rra.audit.dto.AuditRecommendationRequest;
import com.rra.audit.dto.AuditRecommendationResponse;
import com.rra.audit.dto.BulkAuditRecommendationRequest;
import com.rra.audit.dto.BulkAuditRecommendationResponse;
import com.rra.audit.dto.ChangeLogResponse;
import com.rra.audit.dto.DeadlineUpdateRequest;
import com.rra.audit.dto.InternalAuditDispatchRequest;
import com.rra.audit.dto.ReassignRecommendationRequest;
import com.rra.audit.dto.WorkflowUpdateRequest;
import com.rra.audit.client.EvidenceClient;
import com.rra.audit.client.UserClient;
import com.rra.audit.exception.BusinessRuleException;
import com.rra.audit.exception.ResourceNotFoundException;
import com.rra.audit.model.AuditRecommendation;
import com.rra.audit.model.AuditRecommendationChangeLog;
import com.rra.audit.model.Role;
import com.rra.audit.model.UserInfo;
import com.rra.audit.repository.AuditRecommendationRepository;
import com.rra.audit.util.PermissionUtil;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class AuditRecommendationService {

    private final AuditRecommendationRepository auditRecommendationRepository;
    private final CurrentUserContext currentUserContext;
    private final RecommendationNotificationService notificationService;
    private final AuditRecommendationChangeLogService changeLogService;
    private final AuditRecommendationEntityMapper entityMapper;
    private final AuditRecommendationWorkflowService workflowService;
    private final EvidenceClient evidenceClient;
    private final UserClient userClient;

    public AuditRecommendationService(AuditRecommendationRepository auditRecommendationRepository,
                                      CurrentUserContext currentUserContext,
                                      RecommendationNotificationService notificationService,
                                      AuditRecommendationChangeLogService changeLogService,
                                      AuditRecommendationEntityMapper entityMapper,
                                      AuditRecommendationWorkflowService workflowService,
                                      EvidenceClient evidenceClient,
                                      UserClient userClient) {
        this.auditRecommendationRepository = auditRecommendationRepository;
        this.currentUserContext = currentUserContext;
        this.notificationService = notificationService;
        this.changeLogService = changeLogService;
        this.entityMapper = entityMapper;
        this.workflowService = workflowService;
        this.evidenceClient = evidenceClient;
        this.userClient = userClient;
    }

    public BulkAuditRecommendationResponse createBulkRecommendations(BulkAuditRecommendationRequest request,
                                                                      String userEmail, String authToken) {
        UserInfo user = currentUserContext.requireUser(userEmail, authToken);
        if (!PermissionUtil.canUploadOrEditRecommendations(user)) {
            throw new BusinessRuleException("You do not have permission to create audit recommendations");
        }
        if (request.getRecommendations() == null || request.getRecommendations().isEmpty()) {
            throw new BusinessRuleException("At least one recommendation is required");
        }

        List<AuditRecommendationResponse> created = new ArrayList<>();
        List<String> errors = new ArrayList<>();
        for (int i = 0; i < request.getRecommendations().size(); i++) {
            try {
                created.add(createRecommendation(request.getRecommendations().get(i), userEmail, authToken));
            } catch (Exception e) {
                errors.add("Finding " + (i + 1) + ": " + e.getMessage());
            }
        }

        BulkAuditRecommendationResponse resp = new BulkAuditRecommendationResponse();
        resp.setCreated(created);
        resp.setTotalCount(request.getRecommendations().size());
        resp.setSuccessCount(created.size());
        resp.setFailureCount(errors.size());
        return resp;
    }

    public AuditRecommendationResponse createRecommendation(AuditRecommendationRequest request,
                                                             String userEmail, String authToken) {
        UserInfo user = currentUserContext.requireUser(userEmail, authToken);
        if (user.getRole() == null) {
            throw new BusinessRuleException(
                    "Your session has no role assigned. Please log out and log in again, then retry saving.");
        }
        if (!PermissionUtil.canUploadOrEditRecommendations(user)) {
            throw new BusinessRuleException("You do not have permission to create audit recommendations");
        }
        String createRequestKey = request.getCreateRequestKey() != null
                ? request.getCreateRequestKey().trim() : "";
        if (!createRequestKey.isEmpty()) {
            AuditRecommendation alreadyCreated = auditRecommendationRepository
                    .findByCreateRequestKey(createRequestKey).orElse(null);
            if (alreadyCreated != null) {
                if (!user.getEmail().equalsIgnoreCase(alreadyCreated.getUploadedByUserEmail())) {
                    throw new BusinessRuleException("The submission key has already been used.");
                }
                return entityMapper.mapToResponse(alreadyCreated);
            }
        }

        boolean isDraft = isDraftRequest(request);
        if (!isDraft) {
            validateForSubmit(request);
        }

        AuditRecommendation recommendation = entityMapper.mapToEntity(request);
        // A new recommendation cannot carry a final verdict before director review.
        recommendation.setValidationStatus(null);
        if (isDraft) {
            applyDraftDefaults(recommendation);
        }
        recommendation.setUploadedByUserEmail(user.getEmail());
        recommendation.setUploadedAt(LocalDateTime.now());
        recommendation.setCreateRequestKey(createRequestKey.isEmpty() ? null : createRequestKey);
        PermissionUtil.validateRecommendationTypeForCreator(user, recommendation.getRecommendationType());

        if (!isDraft) {
            recommendation.setWorkflowStatus(PermissionUtil.initialDispatchStatus(recommendation.getRecommendationType()));
        }

        String departmentName = request.getResponsibleDepartment();
        if (departmentName == null || departmentName.trim().isEmpty()) {
            departmentName = request.getTargetDepartment();
        }
        if (departmentName == null || departmentName.trim().isEmpty()) {
            departmentName = user.getDepartment();
        }
        if (departmentName != null && !departmentName.trim().isEmpty()) {
            if (recommendation.getResponsibleDepartment() == null) {
                recommendation.setResponsibleDepartment(departmentName.trim());
            }
        } else if (!isDraft) {
            throw new BusinessRuleException("Responsible department must be specified");
        }

        recommendation = auditRecommendationRepository.save(recommendation);

        // Ownership record (uploader) is kept for history; the department's
        // responsible auditor is the queue owner for the recommendation.
        String effectiveDepartment = departmentName != null && !departmentName.trim().isEmpty()
                ? departmentName.trim() : recommendation.getResponsibleDepartment();
        if (effectiveDepartment != null && !effectiveDepartment.trim().isEmpty()) {
            List<String> responsibleAuditors = userClient.findResponsibleAuditors(
                    effectiveDepartment.trim(), authToken);
            if (!responsibleAuditors.isEmpty()) {
                recommendation.setAssignedAuditorEmails(String.join(",", responsibleAuditors));
                recommendation = auditRecommendationRepository.save(recommendation);
            }
        }

        linkEvidenceIfRequested(request, recommendation.getId(), authToken);

        changeLogService.logChange(recommendation, user,
                AuditRecommendationChangeLog.ChangeType.CREATED, null, null, null,
                isDraft ? "Draft saved" : "Recommendation created");

        // Director fan-out must never roll back a successful save — the
        // notification-service may be down during a demo. Best-effort only.
        if (!isDraft) {
            try {
                notificationService.notifyResponsibleAuditorOfAssignment(recommendation, authToken);
                notificationService.notifyDirectorsOfNewRecommendation(recommendation, authToken);
            } catch (Exception notificationError) {
                org.slf4j.LoggerFactory.getLogger(AuditRecommendationService.class)
                        .warn("Post-save notification failed for {}: {}",
                                recommendation.getRecommendationNumber(), notificationError.getMessage());
            }
        }

        return responseForUser(recommendation, user);
    }

/**
 * Routing-related fields whose before/after values are worth recording when a
 * recommendation is updated. Deliberately excludes implementation status, which
 * has its own change type, and the auditor-owned creation fields (type, audit
 * team, category) which routing edits must not touch.
 */
private static final String[] ROUTING_FIELDS = {
        "responsibleDepartment", "responsibleDivision", "responsibleUnit",
        "assignedFocalPerson", "deadline",
        "description", "correctiveActions"
};

private java.util.Map<String, String> routingSnapshot(AuditRecommendation rec) {
    java.util.Map<String, String> snapshot = new java.util.LinkedHashMap<>();
    if (rec == null) {
        return snapshot;
    }
    for (String field : ROUTING_FIELDS) {
        Object value;
        switch (field) {
            case "responsibleDepartment": value = rec.getResponsibleDepartment(); break;
            case "responsibleDivision": value = rec.getResponsibleDivision(); break;
            case "responsibleUnit": value = rec.getResponsibleUnit(); break;
            case "assignedFocalPerson": value = rec.getAssignedFocalPerson(); break;
            case "deadline": value = rec.getDeadline(); break;
            case "description": value = rec.getDescription(); break;
            case "correctiveActions": value = rec.getCorrectiveActions(); break;
            default: value = null;
        }
        snapshot.put(field, value == null ? null : String.valueOf(value).trim());
    }
    return snapshot;
}

/**
 * "Unit: A → B; Deadline: 2026-10-15 → 2026-10-20" for the fields that actually
 * changed, or null when nothing did. Uses the same UPDATED change type and puts
 * the detail in the existing justification column - no new enum needed.
 */
private String routingChangeSummary(java.util.Map<String, String> before,
                                   java.util.Map<String, String> after) {
    if (before == null || after == null) {
        return null;
    }
    List<String> parts = new java.util.ArrayList<>();
    for (String field : ROUTING_FIELDS) {
        String from = before.get(field);
        String to = after.get(field);
        if (java.util.Objects.equals(from, to)) {
            continue;
        }
        String label = Character.toUpperCase(field.charAt(0)) + field.substring(1);
        parts.add(label + ": " + (from == null || from.isEmpty() ? "(none)" : from)
                + " → " + (to == null || to.isEmpty() ? "(none)" : to));
    }
    return parts.isEmpty() ? null : String.join("; ", parts);
}

@Transactional(readOnly = true)
public AuditRecommendationResponse getRecommendationById(Long id, String userEmail, String authToken) {
        AuditRecommendation recommendation = auditRecommendationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Recommendation not found with id: " + id));
        UserInfo user = currentUserContext.requireUser(userEmail, authToken);

        if (!PermissionUtil.canViewRecommendation(user, recommendation)
                && !PermissionUtil.canViewAllRecommendations(user)) {
            throw new AccessDeniedException("You do not have permission to view this recommendation");
        }
        return responseForUser(recommendation, user);
    }

    @Transactional(readOnly = true)
    public List<AuditRecommendationResponse> getAllRecommendations(String userEmail, String authToken) {
        UserInfo user = currentUserContext.requireUser(userEmail, authToken);

        List<AuditRecommendation> recommendations;
        if (PermissionUtil.canUploadOrEditRecommendations(user) || PermissionUtil.canViewAllRecommendations(user)) {
            recommendations = auditRecommendationRepository.findAll();
        } else if (PermissionUtil.isDepartmentalLeader(user)) {
            recommendations = auditRecommendationRepository.findByResponsibleDepartment(user.getDepartment());
        } else {
            recommendations = auditRecommendationRepository.findByResponsibleDepartmentAndDispatchedAtIsNotNull(user.getDepartment());
        }

        return recommendations.stream()
                .filter(rec -> filterForUser(user, rec))
                .filter(rec -> {
                    if (user.getRole() == Role.DEPARTMENTAL_STAFF) {
                        return PermissionUtil.isAssignedAuditee(user, rec);
                    }
                    return true;
                })
                .map(rec -> responseForUser(rec, user))
                .collect(Collectors.toList());
    }

    private AuditRecommendationResponse responseForUser(AuditRecommendation recommendation, UserInfo user) {
        AuditRecommendationResponse response = entityMapper.mapToResponse(recommendation);
        if (user.getRole() == Role.DEPARTMENTAL_STAFF
                && recommendation.getWorkflowStatus() != AuditRecommendation.WorkflowStatus.VALIDATED_BY_DIRECTOR) {
            response.setImplementationStatus(null);
            response.setImplementationStatusJustification(null);
            response.setValidationStatus(null);
            response.setValidatedAt(null);
            response.setValidatedByEmail(null);
        }
        return response;
    }

    public AuditRecommendationResponse updateRecommendation(Long id, AuditRecommendationRequest request,
                                                             String userEmail, String authToken) {
        AuditRecommendation recommendation = auditRecommendationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Recommendation not found with id: " + id));
        UserInfo user = currentUserContext.requireUser(userEmail, authToken);

        if (!PermissionUtil.canViewRecommendation(user, recommendation)) {
            throw new BusinessRuleException("You do not have permission to update this recommendation");
        }
        if (!PermissionUtil.canEditAnyRecommendation(user) && !PermissionUtil.canUploadOrEditRecommendations(user)) {
            throw new BusinessRuleException("You do not have permission to update this recommendation");
        }
        if (request.getValidationStatus() != null && !PermissionUtil.isDirectorForRec(user, recommendation)) {
            throw new BusinessRuleException("Only the responsible director or team leader can set the final validation status.");
        }

        boolean isDraft = isDraftRequest(request);
        if (!isDraft) {
            validateForSubmit(request);
        }

        AuditRecommendation.ImplementationStatus oldImplementationStatus = recommendation.getImplementationStatus();
        AuditRecommendation.WorkflowStatus oldWorkflowStatus = recommendation.getWorkflowStatus();
        // Snapshot before updateEntityFromRequest overwrites, so the audit trail
        // can record what actually changed rather than a bare "updated".
        java.util.Map<String, String> routingBefore = routingSnapshot(recommendation);

        entityMapper.updateEntityFromRequest(recommendation, request);

        boolean transitionedFromDraftToSubmit = false;
        if (oldWorkflowStatus == AuditRecommendation.WorkflowStatus.DRAFT) {
            if (isDraft) {
                applyDraftDefaults(recommendation);
                recommendation.setWorkflowStatus(AuditRecommendation.WorkflowStatus.DRAFT);
            } else {
                recommendation.setWorkflowStatus(PermissionUtil.initialDispatchStatus(recommendation.getRecommendationType()));
                transitionedFromDraftToSubmit = true;
            }
        } else {
            recommendation.setWorkflowStatus(oldWorkflowStatus);
        }

        PermissionUtil.validateRecommendationTypeForCreator(user, recommendation.getRecommendationType());
        recommendation = auditRecommendationRepository.save(recommendation);

        linkEvidenceIfRequested(request, recommendation.getId(), authToken);

        AuditRecommendation.ImplementationStatus newImplementationStatus = recommendation.getImplementationStatus();
        if (!isDraft && oldImplementationStatus != newImplementationStatus) {
            String justification = request.getImplementationStatusJustification();
            if (justification == null || justification.trim().isEmpty()) {
                throw new BusinessRuleException("Justification is required when changing implementation status");
            }
            changeLogService.logChange(recommendation, user,
                    AuditRecommendationChangeLog.ChangeType.IMPLEMENTATION_STATUS_CHANGED,
                    oldImplementationStatus != null ? oldImplementationStatus.name() : null,
                    newImplementationStatus != null ? newImplementationStatus.name() : null,
                    "implementationStatus", justification);
        } else {
            String summary = routingChangeSummary(routingBefore, routingSnapshot(recommendation));
            changeLogService.logChange(recommendation, user,
                    AuditRecommendationChangeLog.ChangeType.UPDATED,
                    null, null, "routing",
                    summary != null && !summary.isEmpty()
                            ? summary
                            : (isDraft ? "Draft saved" : "Recommendation updated"));
        }

        if (!isDraft) {
            if (transitionedFromDraftToSubmit) {
                notificationService.notifyDirectorsOfNewRecommendation(recommendation, authToken);
            }
        }

        return entityMapper.mapToResponse(recommendation);
    }

    private void linkEvidenceIfRequested(AuditRecommendationRequest request, Long recommendationId, String authToken) {
        if (request.getLinkedEvidenceIds() != null && !request.getLinkedEvidenceIds().isEmpty()) {
            try {
                evidenceClient.linkToRecommendation(recommendationId, request.getLinkedEvidenceIds(), authToken);
            } catch (Exception linkError) {
                org.slf4j.LoggerFactory.getLogger(AuditRecommendationService.class)
                        .warn("Post-save evidence linking failed for recommendation {}: {}",
                                recommendationId, linkError.getMessage());
            }
        }
    }

    public AuditRecommendationResponse dispatchToDepartment(Long id, InternalAuditDispatchRequest request,
                                                            String userEmail, String authToken) {
        return workflowService.dispatchToDepartment(id, request, userEmail, authToken);
    }

    public AuditRecommendationResponse internalAuditDirectorDispatch(Long id, InternalAuditDispatchRequest request,
                                                                      String userEmail, String authToken) {
        return workflowService.internalAuditDirectorDispatch(id, request, userEmail, authToken);
    }

    public AuditRecommendationResponse reassignRecommendation(Long id, ReassignRecommendationRequest request,
                                                              String userEmail, String authToken) {
        return workflowService.reassignRecommendation(id, request, userEmail, authToken);
    }

    public AuditRecommendationResponse updateWorkflowStatus(Long id, WorkflowUpdateRequest request,
                                                            String userEmail, String authToken) {
        return workflowService.updateWorkflowStatus(id, request, userEmail, authToken);
    }

    public AuditRecommendationResponse updateDeadline(Long id, DeadlineUpdateRequest request,
                                                      String userEmail, String authToken) {
        AuditRecommendation recommendation = auditRecommendationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Recommendation not found with id: " + id));
        UserInfo user = currentUserContext.requireUser(userEmail, authToken);

        if (!PermissionUtil.canUploadOrEditRecommendations(user)) {
            throw new BusinessRuleException("You do not have permission to modify deadlines");
        }
        if (!PermissionUtil.canViewRecommendation(user, recommendation)) {
            throw new BusinessRuleException("You do not have permission to modify deadlines for this recommendation");
        }

        LocalDate oldDeadline = recommendation.getDeadline();
        recommendation.setDeadline(request.getDeadline());
        recommendation = auditRecommendationRepository.save(recommendation);

        changeLogService.logChange(recommendation, user,
                AuditRecommendationChangeLog.ChangeType.DEADLINE_MODIFIED,
                oldDeadline != null ? oldDeadline.toString() : null, request.getDeadline().toString(),
                "deadline", request.getReason());

        changeLogService.logAdminDeadlineChange(user, recommendation, oldDeadline, request.getDeadline(), request.getReason());
        return entityMapper.mapToResponse(recommendation);
    }

    public void deleteRecommendation(Long id, String userEmail, String authToken) {
        AuditRecommendation recommendation = auditRecommendationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Recommendation not found with id: " + id));
        UserInfo user = currentUserContext.requireUser(userEmail, authToken);

        if (!PermissionUtil.canEditAnyRecommendation(user)) {
            throw new BusinessRuleException("You do not have permission to delete recommendations");
        }
        if (!PermissionUtil.canViewRecommendation(user, recommendation)) {
            throw new BusinessRuleException("You do not have permission to delete this recommendation");
        }

        recommendation.setIsDeleted(true);
        auditRecommendationRepository.save(recommendation);
    }

    @Transactional(readOnly = true)
    public List<ChangeLogResponse> getChangeLogs(Long recommendationId, String userEmail, String authToken) {
        return changeLogService.getChangeLogs(recommendationId, userEmail, authToken);
    }

    // ------------------------------------------------------------------
    // Internal helpers
    // ------------------------------------------------------------------

    private boolean filterForUser(UserInfo user, AuditRecommendation rec) {
        Role role = user.getRole();
        if (role == Role.DIRECTOR_IA || role == Role.INTERNAL_AUDITOR) {
            if (!PermissionUtil.isInternalAuditRecommendation(rec)) return false;
        }
        if (role == Role.TEAM_LEADER_QMS || role == Role.QMS_AUDITOR) {
            if (!PermissionUtil.isQmsRecommendation(rec)) return false;
        }
        if (PermissionUtil.isAuditor(user)) {
            return PermissionUtil.isAuditorForQueue(user, rec);
        }
        if (PermissionUtil.isDepartmentScopedUser(user)) {
            return PermissionUtil.canViewInDepartmentQueue(user, rec);
        }
        return true;
    }

    private boolean isDraftRequest(AuditRecommendationRequest request) {
        if (request.getWorkflowStatus() == null || request.getWorkflowStatus().isBlank()) return true;
        String status = request.getWorkflowStatus().trim();
        // The entry form submits new recommendations for IA review with a
        // SUBMITTED_FOR_VALIDATION marker; treat it as a submit, not a draft.
        if ("SUBMITTED_FOR_VALIDATION".equalsIgnoreCase(status)) return false;
        return "DRAFT".equalsIgnoreCase(status);
    }

    private void validateForSubmit(AuditRecommendationRequest request) {
        boolean hasDepartment = !entityMapper.isBlank(request.getResponsibleDepartment())
                || !entityMapper.isBlank(request.getTargetDepartment());
        if (entityMapper.isBlank(request.getAuditTeam())
                || entityMapper.isBlank(request.getAuditType())
                || entityMapper.isBlank(request.getReportTitle())
                || entityMapper.isBlank(request.getFindingTitle())
                || entityMapper.isBlank(request.getDescription())
                || entityMapper.isBlank(request.getRecommendation())
                || entityMapper.isBlank(request.getRecommendationType())
                || !hasDepartment) {
            throw new BusinessRuleException("Please fill all required fields before submitting the recommendation for validation");
        }
    }

    private void applyDraftDefaults(AuditRecommendation recommendation) {
        if (entityMapper.isBlank(recommendation.getAuditTeam())) recommendation.setAuditTeam("(Draft)");
        if (entityMapper.isBlank(recommendation.getAuditType())) recommendation.setAuditType("(Draft)");
        if (entityMapper.isBlank(recommendation.getReportTitle())) recommendation.setReportTitle("(Draft)");
        if (entityMapper.isBlank(recommendation.getFindingTitle())) recommendation.setFindingTitle("(Draft)");
        if (recommendation.getFindingDescription() == null) recommendation.setFindingDescription("");
        if (recommendation.getDescription() == null) recommendation.setDescription("");
        if (entityMapper.isBlank(recommendation.getRecommendation())) recommendation.setRecommendation("(Draft)");
        if (recommendation.getRecommendationType() == null) recommendation.setRecommendationType(AuditRecommendation.RecommendationType.IA);
        if (recommendation.getWorkflowStatus() == null) recommendation.setWorkflowStatus(AuditRecommendation.WorkflowStatus.DRAFT);
        if (recommendation.getImplementationStatus() == null) recommendation.setImplementationStatus(AuditRecommendation.ImplementationStatus.PENDING);
    }
}
