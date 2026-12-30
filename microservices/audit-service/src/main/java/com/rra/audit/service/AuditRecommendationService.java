package com.rra.audit.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import com.rra.audit.dto.AuditRecommendationRequest;
import com.rra.audit.dto.AuditRecommendationResponse;
import com.rra.audit.dto.AuditeeAssignmentRequest;
import com.rra.audit.dto.BulkAuditRecommendationRequest;
import com.rra.audit.dto.BulkAuditRecommendationResponse;
import com.rra.audit.dto.ChangeLogResponse;
import com.rra.audit.dto.DeadlineUpdateRequest;
import com.rra.audit.dto.InternalAuditDispatchRequest;
import com.rra.audit.dto.ReassignRecommendationRequest;
import com.rra.audit.dto.WorkflowUpdateRequest;
import com.rra.audit.client.EvidenceClient;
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

    public AuditRecommendationService(AuditRecommendationRepository auditRecommendationRepository,
                                      CurrentUserContext currentUserContext,
                                      RecommendationNotificationService notificationService,
                                      AuditRecommendationChangeLogService changeLogService,
                                      AuditRecommendationEntityMapper entityMapper,
                                      AuditRecommendationWorkflowService workflowService,
                                      EvidenceClient evidenceClient) {
        this.auditRecommendationRepository = auditRecommendationRepository;
        this.currentUserContext = currentUserContext;
        this.notificationService = notificationService;
        this.changeLogService = changeLogService;
        this.entityMapper = entityMapper;
        this.workflowService = workflowService;
        this.evidenceClient = evidenceClient;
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
        if (!PermissionUtil.canUploadOrEditRecommendations(user)) {
            throw new BusinessRuleException("You do not have permission to create audit recommendations");
        }

        boolean isDraft = isDraftRequest(request);
        if (!isDraft) {
            validateForSubmit(request);
        }

        boolean usesRoutingPipeline = usesGranularRoutingRequest(request);

        AuditRecommendation recommendation = entityMapper.mapToEntity(request);
        if (isDraft) {
            applyDraftDefaults(recommendation);
        }
        recommendation.setUploadedByUserEmail(user.getEmail());
        recommendation.setUploadedAt(LocalDateTime.now());
        PermissionUtil.validateRecommendationTypeForCreator(user, recommendation.getRecommendationType());

        if (!isDraft) {
            recommendation.setWorkflowStatus(usesRoutingPipeline
                    ? AuditRecommendation.WorkflowStatus.FORWARDED_TO_INTERNAL_AUDIT
                    : AuditRecommendation.WorkflowStatus.PENDING_DISPATCH);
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

        linkEvidenceIfRequested(request, recommendation.getId(), authToken);

        changeLogService.logChange(recommendation, user,
                AuditRecommendationChangeLog.ChangeType.CREATED, null, null, null,
                isDraft ? "Draft saved" : "Recommendation created");

        if (!isDraft) {
            notificationService.notifyDirectorsOfNewRecommendation(recommendation, authToken);
        }

        return entityMapper.mapToResponse(recommendation);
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
        return entityMapper.mapToResponse(recommendation);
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
                .map(entityMapper::mapToResponse)
                .collect(Collectors.toList());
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

        boolean isDraft = isDraftRequest(request);
        if (!isDraft) {
            validateForSubmit(request);
        }

        AuditRecommendation.ImplementationStatus oldImplementationStatus = recommendation.getImplementationStatus();
        AuditRecommendation.WorkflowStatus oldWorkflowStatus = recommendation.getWorkflowStatus();

        entityMapper.updateEntityFromRequest(recommendation, request);

        boolean transitionedFromDraftToSubmit = false;
        if (oldWorkflowStatus == AuditRecommendation.WorkflowStatus.DRAFT) {
            if (isDraft) {
                applyDraftDefaults(recommendation);
                recommendation.setWorkflowStatus(AuditRecommendation.WorkflowStatus.DRAFT);
            } else {
                recommendation.setWorkflowStatus(usesGranularRoutingRequest(request)
                        ? AuditRecommendation.WorkflowStatus.FORWARDED_TO_INTERNAL_AUDIT
                        : AuditRecommendation.WorkflowStatus.PENDING_DISPATCH);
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
            changeLogService.logChange(recommendation, user,
                    AuditRecommendationChangeLog.ChangeType.UPDATED, null, null, null,
                    isDraft ? "Draft saved" : "Recommendation updated");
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
            evidenceClient.linkToRecommendation(recommendationId, request.getLinkedEvidenceIds(), authToken);
        }
    }

    public AuditRecommendationResponse dispatchToDepartment(Long id, String userEmail, String authToken) {
        return workflowService.dispatchToDepartment(id, userEmail, authToken);
    }

    public AuditRecommendationResponse internalAuditDirectorDispatch(Long id, InternalAuditDispatchRequest request,
                                                                      String userEmail, String authToken) {
        return workflowService.internalAuditDirectorDispatch(id, request, userEmail, authToken);
    }

    public AuditRecommendationResponse assignToAuditees(Long id, AuditeeAssignmentRequest request,
                                                        String userEmail, String authToken) {
        return workflowService.assignToAuditees(id, request, userEmail, authToken);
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
            if (!PermissionUtil.isIAEARecommendation(rec)) return false;
        }
        if (role == Role.TEAM_LEADER_QMS || role == Role.QMS_AUDITOR) {
            if (!PermissionUtil.isQmsRecommendation(rec)) return false;
        }
        if (PermissionUtil.isAuditor(user)) {
            return rec.getUploadedByUserEmail() != null && rec.getUploadedByUserEmail().equalsIgnoreCase(user.getEmail());
        }
        if (PermissionUtil.isDepartmentScopedUser(user)) {
            return PermissionUtil.canViewInDepartmentQueue(user, rec);
        }
        return true;
    }

    private boolean isDraftRequest(AuditRecommendationRequest request) {
        if (request.getWorkflowStatus() == null || request.getWorkflowStatus().isBlank()) return true;
        return "DRAFT".equalsIgnoreCase(request.getWorkflowStatus().trim());
    }

    private boolean usesGranularRoutingRequest(AuditRecommendationRequest request) {
        return !entityMapper.isBlank(request.getTargetDepartment())
                || !entityMapper.isBlank(request.getTargetDivision())
                || !entityMapper.isBlank(request.getTargetUnit());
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