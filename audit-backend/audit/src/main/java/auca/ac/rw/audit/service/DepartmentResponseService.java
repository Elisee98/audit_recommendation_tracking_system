package auca.ac.rw.audit.service;

import auca.ac.rw.audit.dto.DepartmentResponseRequest;
import auca.ac.rw.audit.dto.DepartmentResponseResponse;
import auca.ac.rw.audit.model.AuditRecommendation;
import auca.ac.rw.audit.model.DepartmentResponse;
import auca.ac.rw.audit.model.User;
import auca.ac.rw.audit.repository.AuditRecommendationRepository;
import auca.ac.rw.audit.repository.DepartmentResponseRepository;
import auca.ac.rw.audit.repository.UserRepository;
import auca.ac.rw.audit.util.PermissionUtil;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class DepartmentResponseService {
    private final DepartmentResponseRepository responseRepository;
    private final AuditRecommendationRepository recommendationRepository;
    private final UserRepository userRepository;
    private final NotificationService notificationService;
    private final EmailService emailService;

    public DepartmentResponseService(
            DepartmentResponseRepository responseRepository,
            AuditRecommendationRepository recommendationRepository,
            UserRepository userRepository,
            NotificationService notificationService,
            EmailService emailService) {
        this.responseRepository = responseRepository;
        this.recommendationRepository = recommendationRepository;
        this.userRepository = userRepository;
        this.notificationService = notificationService;
        this.emailService = emailService;
    }

    @Transactional
    public DepartmentResponseResponse createOrUpdateResponse(Long recommendationId, DepartmentResponseRequest request, String userEmail) {
        User user = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new RuntimeException("User not found"));

        AuditRecommendation recommendation = recommendationRepository.findById(recommendationId)
                .orElseThrow(() -> new RuntimeException("Recommendation not found"));

        // Check if user is from the responsible department
        if (!user.getDepartment().equals(recommendation.getResponsibleDepartment())) {
            throw new RuntimeException("You can only respond to recommendations assigned to your department");
        }

        // Check if user is focal person or has permission
        if (!PermissionUtil.canRespondToRecommendation(user, recommendation)) {
            throw new RuntimeException("Only departmental users can submit responses");
        }

        // Department can respond while awaiting a response, or while the recommendation is
        // still not fully implemented (partial / in progress / not implemented) — the auditee
        // may keep adding evidence until it is fully implemented.
        if (!canDepartmentRespond(recommendation)) {
            throw new RuntimeException("This recommendation is not ready for a department response yet.");
        }

        // Find existing draft or create new
        DepartmentResponse response = responseRepository
                .findByRecommendationIdAndStatus(recommendationId, DepartmentResponse.ResponseStatus.DRAFT)
                .orElse(new DepartmentResponse());

        response.setRecommendation(recommendation);
        response.setImplementationActivities(request.getImplementationActivities());
        response.setPersonCarriedOut(request.getPersonCarriedOut());
        response.setDescription(request.getDescription());
        response.setComment(request.getComment());
        response.setSubmittedBy(user);
        response.setStatus(DepartmentResponse.ResponseStatus.DRAFT);

        response = responseRepository.save(response);
        return mapToResponse(response);
    }

    @Transactional
    public DepartmentResponseResponse submitToAuditor(Long recommendationId, String userEmail) {
        User user = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new RuntimeException("User not found"));

        DepartmentResponse response = responseRepository
                .findByRecommendationIdAndStatus(recommendationId, DepartmentResponse.ResponseStatus.DRAFT)
                .orElseThrow(() -> new RuntimeException("No draft response found. Please create a response first."));

        // Validate required fields
        if (response.getImplementationActivities() == null || response.getImplementationActivities().trim().isEmpty()) {
            throw new RuntimeException("Implementation activities are required");
        }
        if (response.getPersonCarriedOut() == null || response.getPersonCarriedOut().trim().isEmpty()) {
            throw new RuntimeException("Person who carried out the finding is required");
        }
        if (response.getDescription() == null || response.getDescription().trim().isEmpty()) {
            throw new RuntimeException("Description is required");
        }
        if (response.getComment() == null || response.getComment().trim().isEmpty()) {
            throw new RuntimeException("Comment is required before submitting to Internal Audit");
        }

        AuditRecommendation recommendation = response.getRecommendation();
        if (!canDepartmentRespond(recommendation)) {
            throw new RuntimeException("This recommendation is not ready to be submitted to the auditor.");
        }

        response.setStatus(DepartmentResponse.ResponseStatus.SUBMITTED_TO_AUDITOR);
        response.setSubmittedAt(LocalDateTime.now());
        response = responseRepository.save(response);

        // Update recommendation workflow status -> parallel validation (auditor + director both notified)
        recommendation.setWorkflowStatus(AuditRecommendation.WorkflowStatus.SUBMITTED_FOR_VALIDATION);
        if (recommendation.getSubmittedAt() == null) {
            recommendation.setSubmittedAt(LocalDateTime.now());
        }
        recommendationRepository.save(recommendation);

        // Notify the responsible auditor AND the responsible director — both validate in parallel.
        notificationService.notifyAuditorOfDepartmentResponse(recommendation, response);
        notificationService.notifyDirectorOfSubmission(recommendation);

        return mapToResponse(response);
    }

    @Transactional
    public DepartmentResponseResponse validateByAuditor(Long responseId, boolean approved, String implementationStatus, String comment, String userEmail) {
        User user = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new RuntimeException("User not found"));

        DepartmentResponse response = responseRepository.findById(responseId)
                .orElseThrow(() -> new RuntimeException("Response not found"));

        AuditRecommendation recommendation = response.getRecommendation();

        // Only the auditor responsible for this recommendation's track may validate.
        if (!PermissionUtil.isAuditorForRec(user, recommendation)) {
            throw new RuntimeException("Only the responsible auditor can validate this response.");
        }
        AuditRecommendation.WorkflowStatus ws = recommendation.getWorkflowStatus();
        if (ws != AuditRecommendation.WorkflowStatus.SUBMITTED_FOR_VALIDATION
                && ws != AuditRecommendation.WorkflowStatus.AUDITOR_VALIDATED) {
            throw new RuntimeException("This response is not awaiting auditor validation.");
        }

        // The auditor's verdict is recorded independently (advisory). The director has the final say.
        AuditRecommendation.ImplementationStatus impl = parseImplementationStatus(implementationStatus);
        response.setAuditorVerdict(impl);
        response.setAuditorComment(comment);
        response.setAuditorValidatedBy(user.getEmail());
        response.setAuditorValidatedAt(LocalDateTime.now());

        if (approved) {
            if (impl != null) {
                recommendation.setImplementationStatus(impl);
            }
            if (impl != null && isImplementationIncomplete(impl)) {
                // Not fully implemented yet — send the evidence back so the department can
                // add more and resubmit (the resubmission is then re-validated from scratch).
                response.setStatus(DepartmentResponse.ResponseStatus.RETURNED_TO_DEPARTMENT);
                recommendation.setWorkflowStatus(AuditRecommendation.WorkflowStatus.RETURNED_BY_AUDITOR);
                recommendation.setAuditorReturnComment(comment);
                clearDirectorVerdict(response);
                notificationService.notifyDepartmentOfReturn(recommendation, comment);
            } else {
                // Fully implemented / closed — stay in parallel validation: do NOT auto-forward.
                // The director sees the auditor's verdict and makes the final call (director wins).
                response.setStatus(DepartmentResponse.ResponseStatus.VALIDATED_BY_AUDITOR);
                if (recommendation.getWorkflowStatus() != AuditRecommendation.WorkflowStatus.AUDITOR_VALIDATED) {
                    recommendation.setWorkflowStatus(AuditRecommendation.WorkflowStatus.AUDITOR_VALIDATED);
                }
                notificationService.notifyDirectorOfAuditorValidation(recommendation);
            }
        } else {
            // Auditor returns the evidence to the department — fresh validation required next time.
            response.setStatus(DepartmentResponse.ResponseStatus.RETURNED_TO_DEPARTMENT);
            recommendation.setWorkflowStatus(AuditRecommendation.WorkflowStatus.RETURNED_BY_AUDITOR);
            recommendation.setAuditorReturnComment(comment);
            clearDirectorVerdict(response);
            notificationService.notifyDepartmentOfReturn(recommendation, comment);
        }

        response = responseRepository.save(response);
        recommendationRepository.save(recommendation);

        return mapToResponse(response);
    }

    @Transactional
    public DepartmentResponseResponse validateByDirector(Long responseId, String validationStatus, String comment, String userEmail) {
        User user = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new RuntimeException("User not found"));

        DepartmentResponse response = responseRepository.findById(responseId)
                .orElseThrow(() -> new RuntimeException("Response not found"));

        AuditRecommendation recommendation = response.getRecommendation();

        // Only the director responsible for this recommendation's track may give the final verdict.
        if (!PermissionUtil.isDirectorForRec(user, recommendation)) {
            throw new RuntimeException("Only the responsible director can give the final validation.");
        }
        AuditRecommendation.WorkflowStatus ws = recommendation.getWorkflowStatus();
        if (ws != AuditRecommendation.WorkflowStatus.SUBMITTED_FOR_VALIDATION
                && ws != AuditRecommendation.WorkflowStatus.AUDITOR_VALIDATED
                && ws != AuditRecommendation.WorkflowStatus.PROPOSED_TO_DIRECTOR) {
            throw new RuntimeException("This response is not awaiting director validation.");
        }

        AuditRecommendation.ValidationStatus verdict = parseValidationStatus(validationStatus);
        if (verdict == null) {
            throw new RuntimeException("A valid validation status is required.");
        }

        response.setDirectorVerdict(verdict);
        response.setDirectorComment(comment);
        response.setDirectorValidatedBy(user.getEmail());
        response.setDirectorValidatedAt(LocalDateTime.now());
        boolean closesRecommendation = isValidationClosed(verdict);
        response.setStatus(closesRecommendation
                ? DepartmentResponse.ResponseStatus.VALIDATED_BY_DIRECTOR
                : DepartmentResponse.ResponseStatus.RETURNED_TO_DEPARTMENT);

        // Only the three terminal outcomes close a recommendation. Partial and not
        // implemented remain visible as the latest director assessment while the
        // department supplies another evidence cycle.
        recommendation.setWorkflowStatus(closesRecommendation
                ? AuditRecommendation.WorkflowStatus.VALIDATED_BY_DIRECTOR
                : AuditRecommendation.WorkflowStatus.RETURNED_BY_DIRECTOR);
        recommendation.setValidationStatus(verdict);
        recommendation.setDirectorComment(comment);
        recommendation.setValidatedBy(user);
        recommendation.setValidatedAt(LocalDateTime.now());
        if (!closesRecommendation) {
            recommendation.setAuditorReturnComment(comment);
        }

        response = responseRepository.save(response);
        recommendationRepository.save(recommendation);

        if (closesRecommendation) {
            // The acting director must not receive a notification about their own validation.
            notificationService.notifyRecommendationValidated(recommendation, user.getEmail());
        } else {
            notificationService.notifyDepartmentOfReturn(recommendation, comment);
        }

        return mapToResponse(response);
    }

    @Transactional
    public DepartmentResponseResponse returnByDirector(Long responseId, String comment, String userEmail) {
        User user = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new RuntimeException("User not found"));

        DepartmentResponse response = responseRepository.findById(responseId)
                .orElseThrow(() -> new RuntimeException("Response not found"));

        AuditRecommendation recommendation = response.getRecommendation();

        if (!PermissionUtil.isDirectorForRec(user, recommendation)) {
            throw new RuntimeException("Only the responsible director can return this response.");
        }
        AuditRecommendation.WorkflowStatus ws = recommendation.getWorkflowStatus();
        if (ws != AuditRecommendation.WorkflowStatus.SUBMITTED_FOR_VALIDATION
                && ws != AuditRecommendation.WorkflowStatus.AUDITOR_VALIDATED
                && ws != AuditRecommendation.WorkflowStatus.PROPOSED_TO_DIRECTOR) {
            throw new RuntimeException("This response is not awaiting director validation.");
        }

        response.setStatus(DepartmentResponse.ResponseStatus.RETURNED_TO_DEPARTMENT);
        // Any return clears BOTH verdicts: a resubmission is fresh evidence and must be re-validated.
        clearAuditorVerdict(response);
        clearDirectorVerdict(response);

        recommendation.setWorkflowStatus(AuditRecommendation.WorkflowStatus.RETURNED_BY_DIRECTOR);
        recommendation.setAuditorReturnComment(comment);
        recommendation.setDirectorComment(comment);

        response = responseRepository.save(response);
        recommendationRepository.save(recommendation);

        notificationService.notifyDepartmentOfReturn(recommendation, comment);

        return mapToResponse(response);
    }

    private void clearAuditorVerdict(DepartmentResponse response) {
        response.setAuditorVerdict(null);
        response.setAuditorComment(null);
        response.setAuditorValidatedBy(null);
        response.setAuditorValidatedAt(null);
    }

    private void clearDirectorVerdict(DepartmentResponse response) {
        response.setDirectorVerdict(null);
        response.setDirectorComment(null);
        response.setDirectorValidatedBy(null);
        response.setDirectorValidatedAt(null);
    }

    private AuditRecommendation.ImplementationStatus parseImplementationStatus(String s) {
        if (s == null || s.isBlank()) return null;
        try {
            return AuditRecommendation.ImplementationStatus.valueOf(s.trim().toUpperCase().replace(" ", "_"));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private AuditRecommendation.ValidationStatus parseValidationStatus(String s) {
        if (s == null || s.isBlank()) return null;
        try {
            return AuditRecommendation.ValidationStatus.valueOf(s.trim().toUpperCase().replace(" ", "_"));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private boolean isImplementationIncomplete(AuditRecommendation.ImplementationStatus impl) {
        return impl == AuditRecommendation.ImplementationStatus.PARTIALLY_IMPLEMENTED
                || impl == AuditRecommendation.ImplementationStatus.IN_PROGRESS
                || impl == AuditRecommendation.ImplementationStatus.NOT_IMPLEMENTED;
    }

    private boolean isImplementationClosed(AuditRecommendation.ImplementationStatus impl) {
        return impl == AuditRecommendation.ImplementationStatus.FULLY_IMPLEMENTED
                || impl == AuditRecommendation.ImplementationStatus.NOT_APPLICABLE
                || impl == AuditRecommendation.ImplementationStatus.BEYOND_RRA_MANAGEMENT_CONTROL;
    }

    private boolean isValidationClosed(AuditRecommendation.ValidationStatus status) {
        return status == AuditRecommendation.ValidationStatus.FULLY_IMPLEMENTED
                || status == AuditRecommendation.ValidationStatus.NOT_APPLICABLE
                || status == AuditRecommendation.ValidationStatus.BEYOND_RRA_MANAGEMENT_CONTROL;
    }

    /**
     * The auditee may submit or resubmit after dispatch until the director issues one
     * of the three terminal outcomes. Partial and not implemented require follow-up.
     */
    private boolean canDepartmentRespond(AuditRecommendation recommendation) {
        if (recommendation.getDispatchedAt() == null) {
            return false;
        }
        AuditRecommendation.ValidationStatus vs = recommendation.getValidationStatus();
        if (recommendation.getWorkflowStatus() == AuditRecommendation.WorkflowStatus.VALIDATED_BY_DIRECTOR
                && (vs == null || isValidationClosed(vs))) {
            return false;
        }
        if (isValidationClosed(vs)) {
            return false;
        }
        if (vs == AuditRecommendation.ValidationStatus.PARTIALLY_IMPLEMENTED
                || vs == AuditRecommendation.ValidationStatus.NOT_IMPLEMENTED) {
            return true;
        }
        AuditRecommendation.ImplementationStatus impl = recommendation.getImplementationStatus();
        return impl == null || !isImplementationClosed(impl);
    }

    @Transactional(readOnly = true)
    public DepartmentResponseResponse getResponseByRecommendationId(Long recommendationId, String userEmail) {
        User user = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new RuntimeException("User not found"));

        AuditRecommendation recommendation = recommendationRepository.findById(recommendationId)
                .orElseThrow(() -> new RuntimeException("Recommendation not found"));

        // Auditees cannot view responses (or their recommendation) before dispatch.
        if (!PermissionUtil.canViewRecommendation(user, recommendation)) {
            throw new RuntimeException("You do not have permission to view this response");
        }

        List<DepartmentResponse> responses = responseRepository.findByRecommendationId(recommendationId);

        if (responses.isEmpty()) {
            return null;
        }

        // Return the latest response (highest id).
        DepartmentResponse response = responses.stream()
                .max(Comparator.comparing(DepartmentResponse::getId))
                .orElse(null);
        return mapToResponse(response);
    }

    @Transactional(readOnly = true)
    public List<DepartmentResponseResponse> getPendingResponses(String userEmail) {
        User user = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new RuntimeException("User not found"));

        if (!PermissionUtil.canUploadOrEditRecommendations(user)) {
            throw new RuntimeException("Only auditors can view pending responses");
        }

        List<DepartmentResponse> responses = responseRepository.findByStatus(DepartmentResponse.ResponseStatus.SUBMITTED_TO_AUDITOR);
        return responses.stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    private DepartmentResponseResponse mapToResponse(DepartmentResponse response) {
        return DepartmentResponseResponse.builder()
                .id(response.getId())
                .recommendationId(response.getRecommendation().getId())
                .implementationActivities(response.getImplementationActivities())
                .personCarriedOut(response.getPersonCarriedOut())
                .description(response.getDescription())
                .comment(response.getComment())
                .submittedByEmail(response.getSubmittedBy() != null ? response.getSubmittedBy().getEmail() : null)
                .submittedByName(response.getSubmittedBy() != null ? response.getSubmittedBy().getUserId() : null)
                .submittedAt(response.getSubmittedAt())
                .status(response.getStatus() != null ? response.getStatus().name() : null)
                .createdAt(response.getCreatedAt())
                .updatedAt(response.getUpdatedAt())
                .auditorVerdict(response.getAuditorVerdict() != null ? response.getAuditorVerdict().name() : null)
                .auditorComment(response.getAuditorComment())
                .auditorValidatedBy(response.getAuditorValidatedBy())
                .auditorValidatedAt(response.getAuditorValidatedAt())
                .directorVerdict(response.getDirectorVerdict() != null ? response.getDirectorVerdict().name() : null)
                .directorComment(response.getDirectorComment())
                .directorValidatedBy(response.getDirectorValidatedBy())
                .directorValidatedAt(response.getDirectorValidatedAt())
                .build();
    }
}
