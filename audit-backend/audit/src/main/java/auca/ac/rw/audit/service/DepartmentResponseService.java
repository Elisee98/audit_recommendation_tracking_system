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

        // Update recommendation workflow status -> auditor's 1st-validation queue
        recommendation.setWorkflowStatus(AuditRecommendation.WorkflowStatus.SUBMITTED_FOR_VALIDATION);
        if (recommendation.getSubmittedAt() == null) {
            recommendation.setSubmittedAt(LocalDateTime.now());
        }
        recommendationRepository.save(recommendation);

        // Send notification to auditor
        notificationService.notifyAuditorOfDepartmentResponse(recommendation, response);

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
        if (recommendation.getWorkflowStatus() != AuditRecommendation.WorkflowStatus.SUBMITTED_FOR_VALIDATION) {
            throw new RuntimeException("This response is not awaiting auditor validation.");
        }

        // The auditor's 1st validation records the implementation status (implemented / not implemented / ...).
        AuditRecommendation.ImplementationStatus impl = parseImplementationStatus(implementationStatus);
        if (impl != null) {
            recommendation.setImplementationStatus(impl);
        }

        if (approved) {
            if (isImplementationIncomplete(impl)) {
                response.setStatus(DepartmentResponse.ResponseStatus.RETURNED_TO_DEPARTMENT);
                recommendation.setWorkflowStatus(AuditRecommendation.WorkflowStatus.RETURNED_BY_AUDITOR);
                recommendation.setAuditorReturnComment(comment);
                if (comment != null && !comment.isBlank()) {
                    response.setComment(comment);
                }
                notificationService.notifyDepartmentOfReturn(recommendation, comment);
            } else {
                response.setStatus(DepartmentResponse.ResponseStatus.VALIDATED_BY_AUDITOR);
                recommendation.setWorkflowStatus(AuditRecommendation.WorkflowStatus.PROPOSED_TO_DIRECTOR);
                if (comment != null && !comment.isBlank()) {
                    response.setComment(comment);
                }
                // Forward to the responsible director for final validation
                notificationService.notifyDirectorOfValidatedResponse(recommendation);
            }
        } else {
            response.setStatus(DepartmentResponse.ResponseStatus.RETURNED_TO_DEPARTMENT);
            recommendation.setWorkflowStatus(AuditRecommendation.WorkflowStatus.RETURNED_BY_AUDITOR);
            recommendation.setAuditorReturnComment(comment);
            notificationService.notifyDepartmentOfReturn(recommendation, comment);
        }

        response = responseRepository.save(response);
        recommendationRepository.save(recommendation);

        return mapToResponse(response);
    }

    private AuditRecommendation.ImplementationStatus parseImplementationStatus(String s) {
        if (s == null || s.isBlank()) return null;
        try {
            return AuditRecommendation.ImplementationStatus.valueOf(s.trim().toUpperCase().replace(" ", "_"));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private boolean isImplementationIncomplete(AuditRecommendation.ImplementationStatus impl) {
        return impl == AuditRecommendation.ImplementationStatus.PARTIALLY_IMPLEMENTED
                || impl == AuditRecommendation.ImplementationStatus.IN_PROGRESS
                || impl == AuditRecommendation.ImplementationStatus.NOT_IMPLEMENTED;
    }

    private boolean canDepartmentRespond(AuditRecommendation recommendation) {
        AuditRecommendation.WorkflowStatus ws = recommendation.getWorkflowStatus();
        if (ws == AuditRecommendation.WorkflowStatus.ASSIGNED_TO_FOCAL_PERSON
                || ws == AuditRecommendation.WorkflowStatus.RETURNED_BY_AUDITOR) {
            return true;
        }
        if (ws == AuditRecommendation.WorkflowStatus.SUBMITTED_FOR_VALIDATION) {
            return false;
        }
        return isImplementationIncomplete(recommendation.getImplementationStatus());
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

        // Return the latest response
        DepartmentResponse response = responses.get(responses.size() - 1);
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
                .build();
    }
}
