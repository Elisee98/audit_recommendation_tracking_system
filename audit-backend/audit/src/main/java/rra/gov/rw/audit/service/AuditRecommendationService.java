package rra.gov.rw.audit.service;

import rra.gov.rw.audit.dto.AuditRecommendationRequest;
import rra.gov.rw.audit.dto.AuditRecommendationResponse;
import rra.gov.rw.audit.dto.BulkAuditRecommendationRequest;
import rra.gov.rw.audit.dto.BulkAuditRecommendationResponse;
import rra.gov.rw.audit.dto.ChangeLogResponse;
import rra.gov.rw.audit.dto.DeadlineUpdateRequest;
import rra.gov.rw.audit.dto.ReassignRecommendationRequest;
import rra.gov.rw.audit.dto.WorkflowUpdateRequest;
import rra.gov.rw.audit.model.AdministrativeChangeLog;
import rra.gov.rw.audit.model.AuditRecommendation;
import rra.gov.rw.audit.model.AuditRecommendationChangeLog;
import rra.gov.rw.audit.model.User;
import rra.gov.rw.audit.model.Department;
import rra.gov.rw.audit.model.Role;
import rra.gov.rw.audit.repository.AdministrativeChangeLogRepository;
import rra.gov.rw.audit.repository.AuditRecommendationChangeLogRepository;
import rra.gov.rw.audit.repository.AuditRecommendationRepository;
import rra.gov.rw.audit.repository.DepartmentRepository;
import rra.gov.rw.audit.repository.UserRepository;
import rra.gov.rw.audit.exception.BusinessRuleException;
import rra.gov.rw.audit.exception.ResourceNotFoundException;
import rra.gov.rw.audit.util.PermissionUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AuditRecommendationService {
    private final AuditRecommendationRepository auditRecommendationRepository;
    private final UserRepository userRepository;
    private final DepartmentRepository departmentRepository;
    private final NotificationService notificationService;
    private final EmailService emailService;
    private final AuditRecommendationChangeLogRepository changeLogRepository;
    private final AdministrativeChangeLogRepository adminChangeLogRepository;
    private final EvidenceService evidenceService;

    @Transactional
    public BulkAuditRecommendationResponse createBulkRecommendations(BulkAuditRecommendationRequest request, String userEmail) {
        User user = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        
        if (!PermissionUtil.canUploadOrEditRecommendations(user)) {
            throw new BusinessRuleException("You do not have permission to create audit recommendations");
        }

        if (request.getRecommendations() == null || request.getRecommendations().isEmpty()) {
            throw new BusinessRuleException("At least one recommendation is required");
        }

        List<AuditRecommendationResponse> createdRecommendations = new ArrayList<>();
        List<String> errors = new ArrayList<>();

        for (int i = 0; i < request.getRecommendations().size(); i++) {
            try {
                AuditRecommendationRequest recRequest = request.getRecommendations().get(i);
                AuditRecommendationResponse response = createRecommendation(recRequest, userEmail);
                createdRecommendations.add(response);
            } catch (Exception e) {
                errors.add("Finding " + (i + 1) + ": " + e.getMessage());
            }
        }

        return new BulkAuditRecommendationResponse(createdRecommendations.size(), createdRecommendations, errors);
    }

    @Transactional
    public AuditRecommendationResponse createRecommendation(AuditRecommendationRequest request, String userEmail) {
        // Get user and validate permissions
        User user = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        
        if (!PermissionUtil.canUploadOrEditRecommendations(user)) {
            throw new BusinessRuleException("You do not have permission to create audit recommendations");
        }

        boolean isDraft = isDraftRequest(request);
        if (!isDraft) {
            validateForSubmit(request);
        }
        
        AuditRecommendation         recommendation = mapToEntity(request);
        if (isDraft) {
            applyDraftDefaults(recommendation);
        }
        recommendation.setUploadedBy(user);
        PermissionUtil.validateRecommendationTypeForCreator(user, recommendation.getRecommendationType());

        if (!isDraft) {
            // Auditor submission goes to the responsible director for dispatch — NOT straight to the department.
            recommendation.setWorkflowStatus(AuditRecommendation.WorkflowStatus.PENDING_DISPATCH);
        }

        // Set responsibleDepartmentEntity - use request value or default to user's department
        String departmentName = request.getResponsibleDepartment();
        if (departmentName == null || departmentName.trim().isEmpty()) {
            // Default to user's department if not provided
            departmentName = user.getDepartment();
        }
        
        if (departmentName != null && !departmentName.trim().isEmpty()) {
            Department department = getOrCreateDepartment(departmentName);
            recommendation.setResponsibleDepartmentEntity(department);
            // Also set the string field if it wasn't set
            if (recommendation.getResponsibleDepartment() == null) {
                recommendation.setResponsibleDepartment(departmentName);
            }
        } else if (!isDraft) {
            throw new BusinessRuleException("Responsible department must be specified");
        }
        
        recommendation = auditRecommendationRepository.save(recommendation);

        if (request.getLinkedEvidenceIds() != null && !request.getLinkedEvidenceIds().isEmpty()) {
            evidenceService.linkEvidenceToRecommendation(recommendation.getId(), request.getLinkedEvidenceIds(), userEmail);
        }

        // Log creation
        logChange(
                recommendation,
                user,
                AuditRecommendationChangeLog.ChangeType.CREATED,
                null,
                null,
                null,
                isDraft ? "Draft saved" : "Recommendation created"
        );
        
        if (!isDraft) {
            // Notify the responsible director(s) that a recommendation is awaiting dispatch to the department.
            notificationService.notifyDirectorsOfNewRecommendation(recommendation);
        }

        return mapToResponse(recommendation);
    }

    @Transactional(readOnly = true)
    public AuditRecommendationResponse getRecommendationById(Long id, String userEmail) {
        AuditRecommendation recommendation = auditRecommendationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Recommendation not found with id: " + id));
        
        // Get user and validate permissions
        User user = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        
        if (!PermissionUtil.canViewRecommendation(user, recommendation)
                && !PermissionUtil.canViewAllRecommendations(user)) {
            throw new AccessDeniedException("You do not have permission to view this recommendation");
        }
        
        return mapToResponse(recommendation);
    }

    @Transactional(readOnly = true)
    public List<AuditRecommendationResponse> getAllRecommendations(String userEmail) {
        User user = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        
        List<AuditRecommendation> recommendations;
        
        // Auditors, directors, the Commissioner General, and ADMIN see all records
        if (PermissionUtil.canUploadOrEditRecommendations(user) || PermissionUtil.canViewAllRecommendations(user)) {
            recommendations = auditRecommendationRepository.findAll();
        } else {
            // Departmental staff only see their department's recommendations AFTER the director dispatches them.
            recommendations = auditRecommendationRepository.findByResponsibleDepartmentAndDispatchedAtIsNotNull(user.getDepartment());
        }
        
        return recommendations.stream()
                .filter(rec -> {
                    Role role = user.getRole();
                    // Track scoping: each auditor/director only sees their own track.
                    if (role == Role.DIRECTOR_IA || role == Role.INTERNAL_AUDITOR) {
                        return PermissionUtil.isIAEARecommendation(rec);
                    }
                    if (role == Role.TEAM_LEADER_QMS || role == Role.QMS_AUDITOR) {
                        return PermissionUtil.isQmsRecommendation(rec);
                    }
                    // Department staff see all recommendations for their department (no workflow-status filter).
                    return true; // DEPARTMENTAL_STAFF / COMMISSIONER / ADMIN: see all records in their scope
                })
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    @Transactional
    public AuditRecommendationResponse updateRecommendation(Long id, AuditRecommendationRequest request, String userEmail) {
        AuditRecommendation recommendation = auditRecommendationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Recommendation not found with id: " + id));
        
        // Get user and validate permissions
        User user = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        if (!PermissionUtil.canViewRecommendation(user, recommendation)) {
            throw new BusinessRuleException("You do not have permission to update this recommendation");
        }
        
        // Check if user can edit this recommendation
        if (!PermissionUtil.canEditAnyRecommendation(user)) {
            // If not admin role, check if user can upload/edit (but only their own recommendations)
            if (!PermissionUtil.canUploadOrEditRecommendations(user)) {
                throw new BusinessRuleException("You do not have permission to update this recommendation");
            }
        }

        boolean isDraft = isDraftRequest(request);
        if (!isDraft) {
            validateForSubmit(request);
        }

        // Track old implementation status before update
        AuditRecommendation.ImplementationStatus oldImplementationStatus = recommendation.getImplementationStatus();
        AuditRecommendation.WorkflowStatus oldWorkflowStatus = recommendation.getWorkflowStatus();

        updateEntityFromRequest(recommendation, request);
        
        boolean transitionedFromDraftToSubmit = false;
        if (oldWorkflowStatus == AuditRecommendation.WorkflowStatus.DRAFT) {
            if (isDraft) {
                applyDraftDefaults(recommendation);
                recommendation.setWorkflowStatus(AuditRecommendation.WorkflowStatus.DRAFT);
            } else {
                recommendation.setWorkflowStatus(AuditRecommendation.WorkflowStatus.PENDING_DISPATCH);
                transitionedFromDraftToSubmit = true;
            }
        } else {
            // Preserve the workflow status for live recommendations
            recommendation.setWorkflowStatus(oldWorkflowStatus);
        }
        
        PermissionUtil.validateRecommendationTypeForCreator(user, recommendation.getRecommendationType());
        recommendation = auditRecommendationRepository.save(recommendation);

        if (request.getLinkedEvidenceIds() != null && !request.getLinkedEvidenceIds().isEmpty()) {
            evidenceService.linkEvidenceToRecommendation(recommendation.getId(), request.getLinkedEvidenceIds(), userEmail);
        }

        // If implementation status changed, justification is required and must be logged
        AuditRecommendation.ImplementationStatus newImplementationStatus = recommendation.getImplementationStatus();
        if (!isDraft && oldImplementationStatus != newImplementationStatus) {
            String justification = request.getImplementationStatusJustification();
            if (justification == null || justification.trim().isEmpty()) {
                throw new BusinessRuleException("Justification is required when changing implementation status");
            }

            logChange(
                    recommendation,
                    user,
                    AuditRecommendationChangeLog.ChangeType.IMPLEMENTATION_STATUS_CHANGED,
                    oldImplementationStatus != null ? oldImplementationStatus.name() : null,
                    newImplementationStatus != null ? newImplementationStatus.name() : null,
                    "implementationStatus",
                    justification
            );
        } else {
            // Generic update log
            logChange(
                    recommendation,
                    user,
                    AuditRecommendationChangeLog.ChangeType.UPDATED,
                    null,
                    null,
                    null,
                    isDraft ? "Draft saved" : "Recommendation updated"
            );
        }
        
        if (!isDraft) {
            if (transitionedFromDraftToSubmit) {
                notificationService.notifyDirectorsOfNewRecommendation(recommendation);
            } else {
                // Send notification when recommendation is updated
                notificationService.notifyRecommendationUpdated(recommendation);
            }
        }
        
        return mapToResponse(recommendation);
    }

    /**
     * Director dispatches a recommendation (PENDING_DISPATCH) to its responsible department.
     * Only the responsible director for the track may do this; the department is notified here for the first time.
     */
    @Transactional
    public AuditRecommendationResponse dispatchToDepartment(Long id, String userEmail) {
        AuditRecommendation recommendation = auditRecommendationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Recommendation not found with id: " + id));

        User user = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        if (!PermissionUtil.isDirectorForRec(user, recommendation)) {
            throw new BusinessRuleException("Only the responsible director can dispatch this recommendation to the department.");
        }
        if (recommendation.getWorkflowStatus() != AuditRecommendation.WorkflowStatus.PENDING_DISPATCH) {
            throw new BusinessRuleException("Only recommendations pending dispatch can be dispatched to the department.");
        }
        if (recommendation.getResponsibleDepartment() == null || recommendation.getResponsibleDepartment().isBlank()) {
            throw new BusinessRuleException("A responsible department must be set before dispatching.");
        }

        AuditRecommendation.WorkflowStatus old = recommendation.getWorkflowStatus();
        recommendation.setWorkflowStatus(AuditRecommendation.WorkflowStatus.ASSIGNED_TO_FOCAL_PERSON);
        recommendation.setDispatchedAt(LocalDateTime.now());
        recommendation = auditRecommendationRepository.save(recommendation);

        logChange(
                recommendation, user,
                AuditRecommendationChangeLog.ChangeType.WORKFLOW_STATUS_CHANGED,
                old.name(),
                recommendation.getWorkflowStatus().name(),
                "workflowStatus",
                "Dispatched to department"
        );

        // Department users see + are notified only now.
        notificationService.notifyDepartmentOfDispatch(recommendation);

        return mapToResponse(recommendation);
    }

    /**
     * Reassign a director-validated recommendation to a different department.
     * The original record is left untouched (the old department keeps its closed
     * history); a linked clone is created for the target department, dispatched
     * immediately so the new department can respond and submit evidence.
     * Only the responsible auditor or director for the recommendation's track may do this.
     */
    @Transactional
    public AuditRecommendationResponse reassignRecommendation(Long id, ReassignRecommendationRequest request, String userEmail) {
        AuditRecommendation original = auditRecommendationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Recommendation not found with id: " + id));

        User user = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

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

        Department targetDept = getOrCreateDepartment(targetDepartment);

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
        clone.setResponsibleDepartmentEntity(targetDept);
        clone.setResponsibleDivision(original.getResponsibleDivision());
        clone.setResponsibleUnit(original.getResponsibleUnit());
        clone.setResponsibleStaff(original.getResponsibleStaff());
        clone.setAuditorFollowUp(original.getAuditorFollowUp());
        clone.setValidationAuditor(original.getValidationAuditor());
        clone.setActivities(original.getActivities() != null
                ? new ArrayList<>(original.getActivities()) : new ArrayList<>());
        clone.setUploadedBy(original.getUploadedBy());
        clone.setUploadedAt(original.getUploadedAt());

        // Fresh workflow for the target department.
        clone.setWorkflowStatus(AuditRecommendation.WorkflowStatus.ASSIGNED_TO_FOCAL_PERSON);
        clone.setImplementationStatus(AuditRecommendation.ImplementationStatus.PENDING);
        clone.setDispatchedAt(LocalDateTime.now());
        clone.setStatus("OPEN");
        clone.setValidationStatus(null);
        clone.setValidatedBy(null);
        clone.setValidatedAt(null);
        clone.setSubmittedAt(null);
        clone.setActualImplementationDate(null);
        clone.setImplementationStatusJustification(null);
        clone.setDirectorComment(null);
        clone.setAuditorReturnComment(null);

        clone = auditRecommendationRepository.save(clone);

        String reason = request.getReason() != null ? request.getReason().trim() : "";
        logChange(
                original, user,
                AuditRecommendationChangeLog.ChangeType.REASSIGNED,
                original.getResponsibleDepartment(),
                targetDepartment,
                "responsibleDepartment",
                reason
        );
        logChange(
                clone, user,
                AuditRecommendationChangeLog.ChangeType.REASSIGNED,
                original.getResponsibleDepartment(),
                targetDepartment,
                "responsibleDepartment",
                reason
        );

        // Target department users see + are notified of the new linked instance now.
        notificationService.notifyDepartmentOfDispatch(clone);

        return mapToResponse(clone);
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

    @Transactional
    public AuditRecommendationResponse updateWorkflowStatus(Long id, WorkflowUpdateRequest request, String userEmail) {
        AuditRecommendation recommendation = auditRecommendationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Recommendation not found with id: " + id));
        
        // Get user and validate permissions
        User user = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        if (!PermissionUtil.canViewRecommendation(user, recommendation)) {
            throw new BusinessRuleException("You do not have permission to update workflow status for this recommendation");
        }
        
        // Directors/validators and auditors/commissioners/admins can update workflow
        boolean canEdit     = PermissionUtil.canUploadOrEditRecommendations(user);
        boolean canValidate = PermissionUtil.canValidateRecommendations(user);
        if (!canEdit && !canValidate) {
            throw new BusinessRuleException("You do not have permission to update workflow status");
        }

        if (request.getValidationStatus() != null) {
            recommendation.setValidationStatus(convertValidationStatus(request.getValidationStatus()));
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

        // Store old workflow status BEFORE updating (if workflow status is being updated)
        AuditRecommendation.WorkflowStatus oldWorkflowStatus = recommendation.getWorkflowStatus();
        if (request.getWorkflowStatus() != null) {
            AuditRecommendation.WorkflowStatus newStatus = convertWorkflowStatus(request.getWorkflowStatus());

            // Before allowing submission to validation/auditee, ensure required fields are filled
            if (newStatus == AuditRecommendation.WorkflowStatus.SUBMITTED_FOR_VALIDATION) {
                validateBeforeSubmission(recommendation);
            }

            // Final validation: may happen after the auditor's 1st validation, or directly on a
            // parallel validation (department submission -> auditor + director validate concurrently).
            if (newStatus == AuditRecommendation.WorkflowStatus.VALIDATED_BY_DIRECTOR) {
                boolean validPrevious = oldWorkflowStatus == AuditRecommendation.WorkflowStatus.PROPOSED_TO_DIRECTOR
                        || oldWorkflowStatus == AuditRecommendation.WorkflowStatus.SUBMITTED_FOR_VALIDATION
                        || oldWorkflowStatus == AuditRecommendation.WorkflowStatus.AUDITOR_VALIDATED;
                if (!validPrevious) {
                    throw new BusinessRuleException("Final validation is only allowed after the auditor's validation or while the response is in validation.");
                }
                if (!PermissionUtil.isDirectorForRec(user, recommendation)) {
                    throw new BusinessRuleException("Only the responsible director can give final validation for this recommendation's track.");
                }
            }

            // Director/team leader may return to auditor from PENDING_DISPATCH or PROPOSED_TO_DIRECTOR.
            if (newStatus == AuditRecommendation.WorkflowStatus.RETURNED_TO_AUDITOR) {
                if (oldWorkflowStatus != AuditRecommendation.WorkflowStatus.PENDING_DISPATCH &&
                        oldWorkflowStatus != AuditRecommendation.WorkflowStatus.PROPOSED_TO_DIRECTOR) {
                    throw new BusinessRuleException("A recommendation can only be returned to the auditor from Pending Dispatch or Proposed to Director status.");
                }
                if (!PermissionUtil.isDirectorForRec(user, recommendation)) {
                    throw new BusinessRuleException("Only the responsible director or team leader can return this recommendation to the auditor.");
                }
            }

            recommendation.setWorkflowStatus(newStatus);
        }

        // Persist comments based on who is acting
        if (request.getComment() != null && !request.getComment().isBlank()) {
            recommendation.setDirectorComment(request.getComment());
            // When returning to department or focal person, store it as the auditor return comment
            if (recommendation.getWorkflowStatus() == AuditRecommendation.WorkflowStatus.RETURNED_BY_AUDITOR ||
                recommendation.getWorkflowStatus() == AuditRecommendation.WorkflowStatus.RETURNED_TO_FOCAL_PERSON) {
                recommendation.setAuditorReturnComment(request.getComment());
            }
        }
        if (recommendation.getWorkflowStatus() == AuditRecommendation.WorkflowStatus.VALIDATED_BY_DIRECTOR) {
            recommendation.setValidatedBy(user);
        }

        // Update timestamps based on workflow status
        if (recommendation.getWorkflowStatus() == AuditRecommendation.WorkflowStatus.SUBMITTED_FOR_VALIDATION
                && recommendation.getSubmittedAt() == null) {
            recommendation.setSubmittedAt(LocalDateTime.now());
        }

        if (recommendation.getWorkflowStatus() == AuditRecommendation.WorkflowStatus.VALIDATED_BY_DIRECTOR
                && recommendation.getValidatedAt() == null) {
            recommendation.setValidatedAt(LocalDateTime.now());
        }

        recommendation = auditRecommendationRepository.save(recommendation);

        // Send notifications for workflow status changes
        if (request.getWorkflowStatus() != null && recommendation.getWorkflowStatus() != oldWorkflowStatus) {
            if (recommendation.getWorkflowStatus() == AuditRecommendation.WorkflowStatus.SUBMITTED_FOR_VALIDATION) {
                notificationService.notifyRecommendationSubmitted(recommendation);
            } else if (recommendation.getWorkflowStatus() == AuditRecommendation.WorkflowStatus.VALIDATED_BY_DIRECTOR) {
                notificationService.notifyRecommendationValidated(recommendation);
            } else if (recommendation.getWorkflowStatus() == AuditRecommendation.WorkflowStatus.RETURNED_TO_AUDITOR) {
                notificationService.notifyRecommendationReturnedToAuditor(recommendation);
            } else if (recommendation.getWorkflowStatus() == AuditRecommendation.WorkflowStatus.RETURNED_BY_AUDITOR
                    || recommendation.getWorkflowStatus() == AuditRecommendation.WorkflowStatus.RETURNED_TO_FOCAL_PERSON) {
                // Targeted return notification to dept — includes the return reason in the message
                notificationService.notifyDepartmentOfReturn(recommendation,
                        request.getComment() != null ? request.getComment() : "");
            } else {
                notificationService.notifyRecommendationUpdated(recommendation);
            }

            // Log workflow status change
            logChange(
                    recommendation,
                    user,
                    AuditRecommendationChangeLog.ChangeType.WORKFLOW_STATUS_CHANGED,
                    oldWorkflowStatus != null ? oldWorkflowStatus.name() : null,
                    recommendation.getWorkflowStatus() != null ? recommendation.getWorkflowStatus().name() : null,
                    "workflowStatus",
                    null
            );
        }
        
        return mapToResponse(recommendation);
    }

    @Transactional
    public AuditRecommendationResponse updateDeadline(Long id, DeadlineUpdateRequest request, String userEmail) {
        AuditRecommendation recommendation = auditRecommendationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Recommendation not found with id: " + id));
        
        // Get user and validate permissions
        User user = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        
        // Only auditors can modify deadlines
        if (!PermissionUtil.canUploadOrEditRecommendations(user)) {
            throw new BusinessRuleException("You do not have permission to modify deadlines");
        }

        if (!PermissionUtil.canViewRecommendation(user, recommendation)) {
            throw new BusinessRuleException("You do not have permission to modify deadlines for this recommendation");
        }
        
        LocalDate oldDeadline = recommendation.getDeadline();
        recommendation.setDeadline(request.getDeadline());
        recommendation = auditRecommendationRepository.save(recommendation);
        
        // Log the change in AuditRecommendationChangeLog
        logChange(
                recommendation,
                user,
                AuditRecommendationChangeLog.ChangeType.DEADLINE_MODIFIED,
                oldDeadline != null ? oldDeadline.toString() : null,
                request.getDeadline().toString(),
                "deadline",
                request.getReason()
        );
        
        // Log the administrative change
        AdministrativeChangeLog adminLog = new AdministrativeChangeLog();
        adminLog.setAdminUser(user);
        adminLog.setChangedAt(LocalDateTime.now());
        adminLog.setActionType("DEADLINE_MODIFIED");
        adminLog.setTargetType("AUDIT_RECOMMENDATION");
        adminLog.setTargetId(recommendation.getId());
        adminLog.setTargetIdentifier(recommendation.getRecommendationNumber());
        adminLog.setFieldName("deadline");
        adminLog.setOldValue(oldDeadline != null ? oldDeadline.toString() : null);
        adminLog.setNewValue(request.getDeadline().toString());
        adminLog.setDescription(request.getReason() != null ? request.getReason() : "Deadline modified by auditor");
        adminChangeLogRepository.save(adminLog);
        
        return mapToResponse(recommendation);
    }

    @Transactional
    public void deleteRecommendation(Long id, String userEmail) {
        AuditRecommendation recommendation = auditRecommendationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Recommendation not found with id: " + id));

        User user = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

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
    public List<ChangeLogResponse> getChangeLogs(Long recommendationId, String userEmail) {
        AuditRecommendation recommendation = auditRecommendationRepository.findById(recommendationId)
                .orElseThrow(() -> new ResourceNotFoundException("Recommendation not found with id: " + recommendationId));
        
        // Get user and validate permissions
        User user = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        
        if (!PermissionUtil.canViewRecommendation(user, recommendation)) {
            throw new AccessDeniedException("You do not have permission to view change logs for this recommendation");
        }
        
        List<AuditRecommendationChangeLog> logs = changeLogRepository.findByRecommendationIdOrderByChangedAtDesc(recommendationId);
        
        return logs.stream()
                .map(this::mapToChangeLogResponse)
                .collect(Collectors.toList());
    }

    private ChangeLogResponse mapToChangeLogResponse(AuditRecommendationChangeLog log) {
        return ChangeLogResponse.builder()
                .id(log.getId())
                .recommendationId(log.getRecommendation().getId())
                .changedByEmail(log.getChangedBy().getEmail())
                .changedByName(log.getChangedBy().getUserId()) // Use userId as name since User doesn't have a name field
                .changedAt(log.getChangedAt())
                .changeType(log.getChangeType() != null ? log.getChangeType().name() : null)
                .fieldName(log.getFieldName())
                .oldValue(log.getOldValue())
                .newValue(log.getNewValue())
                .justification(log.getJustification())
                .build();
    }

    private AuditRecommendation mapToEntity(AuditRecommendationRequest request) {
        AuditRecommendation recommendation = new AuditRecommendation();
        
        // Basic Information
        recommendation.setAuditTeam(request.getAuditTeam());
        recommendation.setAuditType(request.getAuditType());
        recommendation.setAuditEngagementTitle(request.getAuditEngagementTitle());
        recommendation.setReportTitle(request.getReportTitle());
        recommendation.setReportScope(request.getReportScope());
        
        // Finding and Recommendation
        recommendation.setFindingTitle(request.getFindingTitle());
        recommendation.setFindingDescription(request.getDescription()); // Map description to findingDescription
        recommendation.setDescription(request.getDescription());
        recommendation.setRecommendation(request.getRecommendation());
        recommendation.setRecommendationDetail(request.getRecommendationDetail());
        recommendation.setRecommendationType(
                AuditRecommendation.RecommendationType.fromString(request.getRecommendationType()));
        // Set category - validate against check constraint allowed values
        String category = request.getCategory();
        if (category == null || category.trim().isEmpty()) {
            category = "INTERNAL_AUDIT"; // Default to INTERNAL_AUDIT (valid check constraint value)
        } else {
            // Normalize to match constraint values
            category = normalizeCategory(category);
        }
        recommendation.setCategory(category);
        
        // Set status - validate against check constraint
        // Default to PENDING if not provided (must match audit_recommendations_status_check constraint)
        String status = normalizeStatus(null); // Will default to valid value
        recommendation.setStatus(status);
        
        // Implementation Details
        recommendation.setCorrectiveActions(request.getCorrectiveActions());
        recommendation.setImplementationTimeline(request.getImplementationTimeline());
        recommendation.setDeadline(request.getDeadline());
        recommendation.setInitialDeadline(request.getInitialDeadline() != null ? request.getInitialDeadline() : request.getDeadline());
        recommendation.setActualImplementationDate(request.getActualImplementationDate());
        recommendation.setResponsibleDepartment(request.getResponsibleDepartment());
        recommendation.setResponsibleDivision(request.getResponsibleDivision());
        recommendation.setResponsibleUnit(request.getResponsibleUnit());
        recommendation.setResponsibleStaff(request.getResponsibleStaff());
        
        // Set responsibleDepartmentEntity if responsibleDepartment is provided
        if (request.getResponsibleDepartment() != null && !request.getResponsibleDepartment().trim().isEmpty()) {
            Department department = getOrCreateDepartment(request.getResponsibleDepartment());
            recommendation.setResponsibleDepartmentEntity(department);
        }
        
        if (request.getImplementationStatus() != null) {
            recommendation.setImplementationStatus(convertImplementationStatus(request.getImplementationStatus()));
        }

        recommendation.setImplementationStatusJustification(request.getImplementationStatusJustification());
        recommendation.setAuditorFollowUp(request.getAuditorFollowUp());
        
        // Activities
        if (request.getActivities() != null) {
            recommendation.setActivities(request.getActivities());
        }
        
        // Assignment Information
        recommendation.setAssignedFocalPerson(request.getFocalPerson());
        recommendation.setAssignedImplementingStaff(request.getImplementingStaff());
        recommendation.setValidationAuditor(request.getValidationAuditor());
        
        // Workflow Status
        if (request.getWorkflowStatus() != null) {
            recommendation.setWorkflowStatus(convertWorkflowStatus(request.getWorkflowStatus()));
        }
        
        if (request.getValidationStatus() != null) {
            recommendation.setValidationStatus(convertValidationStatus(request.getValidationStatus()));
        }
        
        return recommendation;
    }

    private void updateEntityFromRequest(AuditRecommendation recommendation, AuditRecommendationRequest request) {
        // Basic Information
        if (request.getAuditTeam() != null) recommendation.setAuditTeam(request.getAuditTeam());
        if (request.getAuditType() != null) recommendation.setAuditType(request.getAuditType());
        if (request.getAuditEngagementTitle() != null) recommendation.setAuditEngagementTitle(request.getAuditEngagementTitle());
        if (request.getReportTitle() != null) recommendation.setReportTitle(request.getReportTitle());
        if (request.getReportScope() != null) recommendation.setReportScope(request.getReportScope());
        
        // Finding and Recommendation
        if (request.getFindingTitle() != null) recommendation.setFindingTitle(request.getFindingTitle());
        if (request.getDescription() != null) {
            recommendation.setFindingDescription(request.getDescription()); // Map description to findingDescription
            recommendation.setDescription(request.getDescription());
        }
        if (request.getRecommendation() != null) recommendation.setRecommendation(request.getRecommendation());
        if (request.getRecommendationDetail() != null) recommendation.setRecommendationDetail(request.getRecommendationDetail());
        if (request.getRecommendationType() != null) {
            recommendation.setRecommendationType(
                    AuditRecommendation.RecommendationType.fromString(request.getRecommendationType()));
        }
        if (request.getCategory() != null && !request.getCategory().trim().isEmpty()) {
            String normalizedCategory = normalizeCategory(request.getCategory());
            recommendation.setCategory(normalizedCategory);
        }
        
        // Implementation Details
        if (request.getCorrectiveActions() != null) recommendation.setCorrectiveActions(request.getCorrectiveActions());
        if (request.getImplementationTimeline() != null) recommendation.setImplementationTimeline(request.getImplementationTimeline());
        if (request.getDeadline() != null) recommendation.setDeadline(request.getDeadline());
        if (request.getInitialDeadline() != null) recommendation.setInitialDeadline(request.getInitialDeadline());
        if (request.getActualImplementationDate() != null) recommendation.setActualImplementationDate(request.getActualImplementationDate());
        if (request.getResponsibleDepartment() != null) {
            recommendation.setResponsibleDepartment(request.getResponsibleDepartment());
            // Update responsibleDepartmentEntity when responsibleDepartment changes
            Department department = getOrCreateDepartment(request.getResponsibleDepartment());
            recommendation.setResponsibleDepartmentEntity(department);
        }
        if (request.getResponsibleDivision() != null) recommendation.setResponsibleDivision(request.getResponsibleDivision());
        if (request.getResponsibleUnit() != null) recommendation.setResponsibleUnit(request.getResponsibleUnit());
        if (request.getResponsibleStaff() != null) recommendation.setResponsibleStaff(request.getResponsibleStaff());
        if (request.getImplementationStatus() != null) {
            recommendation.setImplementationStatus(convertImplementationStatus(request.getImplementationStatus()));
        }
        if (request.getImplementationStatusJustification() != null) {
            recommendation.setImplementationStatusJustification(request.getImplementationStatusJustification());
        }
        if (request.getAuditorFollowUp() != null) recommendation.setAuditorFollowUp(request.getAuditorFollowUp());
        
        // Activities
        if (request.getActivities() != null) recommendation.setActivities(request.getActivities());
        
        // Assignment Information
        if (request.getFocalPerson() != null) recommendation.setAssignedFocalPerson(request.getFocalPerson());
        if (request.getImplementingStaff() != null) recommendation.setAssignedImplementingStaff(request.getImplementingStaff());
        if (request.getValidationAuditor() != null) recommendation.setValidationAuditor(request.getValidationAuditor());
        
        // Workflow Status
        if (request.getWorkflowStatus() != null) {
            recommendation.setWorkflowStatus(convertWorkflowStatus(request.getWorkflowStatus()));
        }
        if (request.getValidationStatus() != null) {
            recommendation.setValidationStatus(convertValidationStatus(request.getValidationStatus()));
        }
    }

    public AuditRecommendationResponse mapToResponse(AuditRecommendation recommendation) {
        return AuditRecommendationResponse.builder()
                .id(recommendation.getId())
                .recommendationNumber(recommendation.getRecommendationNumber())
                .parentRecommendationId(recommendation.getParentRecommendationId())
                .auditTeam(recommendation.getAuditTeam())
                .auditType(recommendation.getAuditType())
                .auditEngagementTitle(recommendation.getAuditEngagementTitle())
                .reportTitle(recommendation.getReportTitle())
                .reportScope(recommendation.getReportScope())
                .findingTitle(recommendation.getFindingTitle())
                .description(recommendation.getFindingDescription() != null ? recommendation.getFindingDescription() : recommendation.getDescription())
                .recommendation(recommendation.getRecommendation())
                .recommendationDetail(recommendation.getRecommendationDetail())
                .recommendationType(recommendation.getRecommendationType() != null
                        ? recommendation.getRecommendationType().name() : null)
                .category(recommendation.getCategory())
                .correctiveActions(recommendation.getCorrectiveActions())
                .implementationTimeline(recommendation.getImplementationTimeline())
                .deadline(recommendation.getDeadline())
                .initialDeadline(recommendation.getInitialDeadline())
                .actualImplementationDate(recommendation.getActualImplementationDate())
                .responsibleDepartment(recommendation.getResponsibleDepartment())
                .responsibleDivision(recommendation.getResponsibleDivision())
                .responsibleUnit(recommendation.getResponsibleUnit())
                .responsibleStaff(recommendation.getResponsibleStaff())
                .implementationStatus(recommendation.getImplementationStatus() != null
                        ? recommendation.getImplementationStatus().name() : null)
                .auditorFollowUp(recommendation.getAuditorFollowUp())
                .activities(recommendation.getActivities())
                .assignedFocalPerson(recommendation.getAssignedFocalPerson())
                .assignedImplementingStaff(recommendation.getAssignedImplementingStaff())
                .validationAuditor(recommendation.getValidationAuditor())
                .workflowStatus(recommendation.getWorkflowStatus() != null
                        ? recommendation.getWorkflowStatus().name() : null)
                .validationStatus(recommendation.getValidationStatus() != null
                        ? recommendation.getValidationStatus().name() : null)
                .directorComment(recommendation.getDirectorComment())
                .auditorReturnComment(recommendation.getAuditorReturnComment())
                .validatedByName(recommendation.getValidatedBy() != null
                        ? recommendation.getValidatedBy().getUserId() : null)
                .implementationStatusJustification(recommendation.getImplementationStatusJustification())
                .uploadedAt(recommendation.getUploadedAt())
                .submittedAt(recommendation.getSubmittedAt())
                .dispatchedAt(recommendation.getDispatchedAt())
                .validatedAt(recommendation.getValidatedAt())
                .createdAt(recommendation.getCreatedAt())
                .updatedAt(recommendation.getUpdatedAt())
                .build();
    }

    /**
     * Ensure all mandatory fields are filled before a recommendation can be submitted
     * to the auditee (SUBMITTED_FOR_VALIDATION workflow status).
     */
    private void validateBeforeSubmission(AuditRecommendation recommendation) {
        if (isBlank(recommendation.getAuditTeam())
                || isBlank(recommendation.getAuditType())
                || isBlank(recommendation.getReportTitle())
                || isBlank(recommendation.getFindingTitle())
                || isBlank(recommendation.getDescription())
                || isBlank(recommendation.getRecommendation())
                || recommendation.getRecommendationType() == null
                || isBlank(recommendation.getResponsibleDepartment())) {
            throw new BusinessRuleException("Please fill all required fields before submitting the recommendation for validation");
        }
    }

    private boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }

    private void logChange(
            AuditRecommendation recommendation,
            User user,
            AuditRecommendationChangeLog.ChangeType changeType,
            String oldValue,
            String newValue,
            String fieldName,
            String justification
    ) {
        AuditRecommendationChangeLog log = new AuditRecommendationChangeLog();
        log.setRecommendation(recommendation);
        log.setChangedBy(user);
        log.setChangeType(changeType);
        log.setFieldName(fieldName);
        log.setOldValue(oldValue);
        log.setNewValue(newValue);
        log.setJustification(justification);
        changeLogRepository.save(log);
    }

    private boolean isDraftRequest(AuditRecommendationRequest request) {
        if (request.getWorkflowStatus() == null || request.getWorkflowStatus().isBlank()) {
            return true;
        }
        return "DRAFT".equalsIgnoreCase(request.getWorkflowStatus().trim());
    }

    private void validateForSubmit(AuditRecommendationRequest request) {
        if (isBlank(request.getAuditTeam())
                || isBlank(request.getAuditType())
                || isBlank(request.getReportTitle())
                || isBlank(request.getFindingTitle())
                || isBlank(request.getDescription())
                || isBlank(request.getRecommendation())
                || isBlank(request.getRecommendationType())
                || isBlank(request.getResponsibleDepartment())) {
            throw new BusinessRuleException("Please fill all required fields before submitting the recommendation for validation");
        }
    }

    private void applyDraftDefaults(AuditRecommendation recommendation) {
        if (isBlank(recommendation.getAuditTeam())) {
            recommendation.setAuditTeam("(Draft)");
        }
        if (isBlank(recommendation.getAuditType())) {
            recommendation.setAuditType("(Draft)");
        }
        if (isBlank(recommendation.getReportTitle())) {
            recommendation.setReportTitle("(Draft)");
        }
        if (isBlank(recommendation.getFindingTitle())) {
            recommendation.setFindingTitle("(Draft)");
        }
        if (recommendation.getFindingDescription() == null) {
            recommendation.setFindingDescription("");
        }
        if (recommendation.getDescription() == null) {
            recommendation.setDescription("");
        }
        if (isBlank(recommendation.getRecommendation())) {
            recommendation.setRecommendation("(Draft)");
        }
        if (recommendation.getRecommendationType() == null) {
            recommendation.setRecommendationType(AuditRecommendation.RecommendationType.IA);
        }
        if (recommendation.getWorkflowStatus() == null) {
            recommendation.setWorkflowStatus(AuditRecommendation.WorkflowStatus.DRAFT);
        }
        if (recommendation.getImplementationStatus() == null) {
            recommendation.setImplementationStatus(AuditRecommendation.ImplementationStatus.PENDING);
        }
    }

    private AuditRecommendation.WorkflowStatus convertWorkflowStatus(String status) {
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

    private AuditRecommendation.ValidationStatus convertValidationStatus(String status) {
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

    private AuditRecommendation.ImplementationStatus convertImplementationStatus(String status) {
        if (status == null) return AuditRecommendation.ImplementationStatus.PENDING;
        String normalized = status.replace(" ", "_").toUpperCase();
        try {
            return AuditRecommendation.ImplementationStatus.valueOf(normalized);
        } catch (IllegalArgumentException e) {
            // Map common variations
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
     * Get or create a Department by name.
     * If the department doesn't exist, it will be created with a generated code.
     */
    private Department getOrCreateDepartment(String departmentName) {
        if (departmentName == null || departmentName.trim().isEmpty()) {
            throw new BusinessRuleException("Department name cannot be null or empty");
        }
        
        return departmentRepository.findByName(departmentName.trim())
                .orElseGet(() -> {
                    // Create new department if it doesn't exist
                    Department newDepartment = new Department();
                    newDepartment.setName(departmentName.trim());
                    // Generate a code from the department name (uppercase, replace spaces with underscores)
                    String code = departmentName.trim().toUpperCase()
                            .replaceAll("\\s+", "_")
                            .replaceAll("[^A-Z0-9_]", "");
                    // Ensure code is unique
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

    /**
     * Normalize and validate category value against database check constraint.
     * Allowed values: INTERNAL_AUDIT, EXTERNAL_AUDIT, QMS_INTERNAL, QMS_EXTERNAL
     * Returns INTERNAL_AUDIT as default if value is invalid.
     */
    private String normalizeCategory(String category) {
        if (category == null || category.trim().isEmpty()) {
            return "INTERNAL_AUDIT";
        }
        
        // Normalize to match constraint values (uppercase, replace spaces with underscores)
        String normalized = category.trim().toUpperCase().replace(" ", "_");
        
        // Validate against check constraint allowed values
        if (normalized.equals("INTERNAL_AUDIT") || 
            normalized.equals("EXTERNAL_AUDIT") || 
            normalized.equals("QMS_INTERNAL") || 
            normalized.equals("QMS_EXTERNAL")) {
            return normalized;
        }
        
        // Map common variations to valid values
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
                // Default to INTERNAL_AUDIT if value doesn't match any pattern
                return "INTERNAL_AUDIT";
        }
    }

    /**
     * Normalize and validate status value against database check constraint.
     * Allowed values need to match audit_recommendations_status_check constraint.
     * Common values might be: PENDING, OPEN, CLOSED, RESOLVED, NEW
     * Returns PENDING as default if value is invalid or null.
     * TODO: Update this method once the exact constraint definition is known
     */
    private String normalizeStatus(String status) {
        if (status == null || status.trim().isEmpty()) {
            return "PENDING"; // Default status
        }
        
        // Normalize to uppercase
        String normalized = status.trim().toUpperCase();
        
        // Common status values (update based on actual constraint)
        // Try common values first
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
                // Default to PENDING if value doesn't match known patterns
                return "PENDING";
        }
    }
}

