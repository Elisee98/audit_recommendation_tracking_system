package com.rra.audit.service;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

import com.rra.audit.dto.DepartmentResponseRequest;
import com.rra.audit.dto.DepartmentResponseResponse;
import com.rra.audit.exception.BusinessRuleException;
import com.rra.audit.exception.ResourceNotFoundException;
import com.rra.audit.model.AuditRecommendation;
import com.rra.audit.model.DepartmentResponse;
import com.rra.audit.model.UserInfo;
import com.rra.audit.repository.AuditRecommendationRepository;
import com.rra.audit.repository.DepartmentResponseRepository;
import com.rra.audit.util.PermissionUtil;
import com.rra.audit.util.RecommendationWorkflowPolicy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class DepartmentResponseService {

    private final DepartmentResponseRepository responseRepository;
    private final AuditRecommendationRepository recommendationRepository;
    private final CurrentUserContext currentUserContext;
    private final RecommendationNotificationService notificationService;

    public DepartmentResponseService(DepartmentResponseRepository responseRepository,
                                     AuditRecommendationRepository recommendationRepository,
                                     CurrentUserContext currentUserContext,
                                     RecommendationNotificationService notificationService) {
        this.responseRepository = responseRepository;
        this.recommendationRepository = recommendationRepository;
        this.currentUserContext = currentUserContext;
        this.notificationService = notificationService;
    }

    public DepartmentResponseResponse createOrUpdateResponse(Long recommendationId, DepartmentResponseRequest request,
                                                             String userEmail, String authToken) {
        UserInfo user = currentUserContext.requireUser(userEmail, authToken);

        AuditRecommendation recommendation = recommendationRepository.findById(recommendationId)
                .orElseThrow(() -> new ResourceNotFoundException("Recommendation not found"));

        if (user.getDepartment() == null
                || !user.getDepartment().equals(recommendation.getResponsibleDepartment())) {
            throw new BusinessRuleException("You can only respond to recommendations assigned to your department");
        }
        if (!PermissionUtil.canRespondToRecommendation(user, recommendation)) {
            throw new BusinessRuleException("Only departmental users can submit responses");
        }
        if (!RecommendationWorkflowPolicy.canDepartmentRespond(recommendation)) {
            throw new BusinessRuleException("This recommendation is not ready for a department response yet.");
        }

        DepartmentResponse response = responseRepository
                .findByRecommendationIdAndStatus(recommendationId, DepartmentResponse.ResponseStatus.DRAFT)
                .orElse(new DepartmentResponse());

        response.setRecommendation(recommendation);
        response.setImplementationActivities(request.getImplementationActivities());
        response.setPersonCarriedOut(request.getPersonCarriedOut());
        response.setDescription(request.getDescription());
        response.setComment(request.getComment());
        response.setSubmittedByEmail(user.getEmail());
        response.setSubmittedByName(user.getUserId());
        response.setStatus(DepartmentResponse.ResponseStatus.DRAFT);

        response = responseRepository.save(response);
        return mapToResponse(response);
    }

    public DepartmentResponseResponse submitToAuditor(Long recommendationId, String userEmail, String authToken) {
        UserInfo user = currentUserContext.requireUser(userEmail, authToken);

        DepartmentResponse response = responseRepository
                .findByRecommendationIdAndStatus(recommendationId, DepartmentResponse.ResponseStatus.DRAFT)
                .orElseThrow(() -> new ResourceNotFoundException("No draft response found. Please create a response first."));

        if (response.getImplementationActivities() == null || response.getImplementationActivities().trim().isEmpty()) {
            throw new BusinessRuleException("Implementation activities are required");
        }
        if (response.getPersonCarriedOut() == null || response.getPersonCarriedOut().trim().isEmpty()) {
            throw new BusinessRuleException("Person / team who carried out the finding is required");
        }

        AuditRecommendation recommendation = response.getRecommendation();
        if (!RecommendationWorkflowPolicy.canDepartmentRespond(recommendation)) {
            throw new BusinessRuleException("This recommendation is not ready to be submitted to the auditor.");
        }

        response.setStatus(DepartmentResponse.ResponseStatus.SUBMITTED_TO_AUDITOR);
        response.setSubmittedAt(LocalDateTime.now());
        response = responseRepository.save(response);

        recommendation.setWorkflowStatus(AuditRecommendation.WorkflowStatus.SUBMITTED_FOR_VALIDATION);
        if (recommendation.getSubmittedAt() == null) {
            recommendation.setSubmittedAt(LocalDateTime.now());
        }
        recommendationRepository.save(recommendation);

        notificationService.notifyRecommendationSubmitted(recommendation, authToken);

        return mapToResponse(response);
    }

    public DepartmentResponseResponse validateByAuditor(Long responseId, boolean approved,
                                                        String implementationStatus, String comment,
                                                        String userEmail, String authToken) {
        UserInfo user = currentUserContext.requireUser(userEmail, authToken);

        DepartmentResponse response = responseRepository.findById(responseId)
                .orElseThrow(() -> new ResourceNotFoundException("Response not found"));

        AuditRecommendation recommendation = response.getRecommendation();

        if (!PermissionUtil.isAuditorForRec(user, recommendation)) {
            throw new BusinessRuleException("Only the responsible auditor can validate this response.");
        }
        AuditRecommendation.WorkflowStatus ws = recommendation.getWorkflowStatus();
        if (ws != AuditRecommendation.WorkflowStatus.SUBMITTED_FOR_VALIDATION
                && ws != AuditRecommendation.WorkflowStatus.AUDITOR_VALIDATED) {
            throw new BusinessRuleException("This response is not awaiting auditor validation.");
        }

        AuditRecommendation.ImplementationStatus impl = parseImplementationStatus(implementationStatus);
        response.setAuditorVerdict(impl);
        response.setAuditorComment(comment);
        response.setAuditorValidatedBy(user.getEmail());
        response.setAuditorValidatedAt(LocalDateTime.now());

        if (approved) {
            if (impl != null) {
                recommendation.setImplementationStatus(impl);
            }
            response.setStatus(DepartmentResponse.ResponseStatus.VALIDATED_BY_AUDITOR);
            if (recommendation.getWorkflowStatus() != AuditRecommendation.WorkflowStatus.AUDITOR_VALIDATED) {
                recommendation.setWorkflowStatus(AuditRecommendation.WorkflowStatus.AUDITOR_VALIDATED);
            }
            notificationService.notifyRecommendationValidated(recommendation, authToken);
        } else {
            response.setStatus(DepartmentResponse.ResponseStatus.RETURNED_TO_DEPARTMENT);
            recommendation.setWorkflowStatus(AuditRecommendation.WorkflowStatus.RETURNED_BY_AUDITOR);
            recommendation.setAuditorReturnComment(comment);
            clearDirectorVerdict(response);
            notificationService.notifyDepartmentOfReturn(recommendation, comment, authToken);
        }

        response = responseRepository.save(response);
        recommendationRepository.save(recommendation);

        return mapToResponse(response);
    }

    public DepartmentResponseResponse validateByDirector(Long responseId, String validationStatus, String comment,
                                                         String userEmail, String authToken) {
        UserInfo user = currentUserContext.requireUser(userEmail, authToken);

        DepartmentResponse response = responseRepository.findById(responseId)
                .orElseThrow(() -> new ResourceNotFoundException("Response not found"));

        AuditRecommendation recommendation = response.getRecommendation();

        if (!PermissionUtil.isDirectorForRec(user, recommendation)) {
            throw new BusinessRuleException("Only the responsible director can give the final validation.");
        }
        AuditRecommendation.WorkflowStatus ws = recommendation.getWorkflowStatus();
        if (ws != AuditRecommendation.WorkflowStatus.SUBMITTED_FOR_VALIDATION
                && ws != AuditRecommendation.WorkflowStatus.AUDITOR_VALIDATED
                && ws != AuditRecommendation.WorkflowStatus.PROPOSED_TO_DIRECTOR) {
            throw new BusinessRuleException("This response is not awaiting director validation.");
        }

        AuditRecommendation.ValidationStatus verdict = parseValidationStatus(validationStatus);
        if (verdict == null) {
            throw new BusinessRuleException("A valid validation status is required.");
        }

        response.setDirectorVerdict(verdict);
        response.setDirectorComment(comment);
        response.setDirectorValidatedBy(user.getEmail());
        response.setDirectorValidatedAt(LocalDateTime.now());
        boolean closesRecommendation = RecommendationWorkflowPolicy.isTerminalOutcome(verdict);
        response.setStatus(closesRecommendation
                ? DepartmentResponse.ResponseStatus.VALIDATED_BY_DIRECTOR
                : DepartmentResponse.ResponseStatus.RETURNED_TO_DEPARTMENT);

        recommendation.setWorkflowStatus(closesRecommendation
                ? AuditRecommendation.WorkflowStatus.VALIDATED_BY_DIRECTOR
                : AuditRecommendation.WorkflowStatus.RETURNED_BY_DIRECTOR);
        recommendation.setValidationStatus(verdict);
        recommendation.setDirectorComment(comment);
        recommendation.setValidatedByUserEmail(user.getEmail());
        recommendation.setValidatedAt(LocalDateTime.now());
        if (!closesRecommendation) {
            recommendation.setAuditorReturnComment(comment);
        }

        response = responseRepository.save(response);
        recommendationRepository.save(recommendation);

        if (closesRecommendation) {
            notificationService.notifyRecommendationValidated(recommendation, authToken);
        } else {
            notificationService.notifyDepartmentOfReturn(recommendation, comment, authToken);
        }

        return mapToResponse(response);
    }

    public DepartmentResponseResponse returnByDirector(Long responseId, String comment,
                                                        String userEmail, String authToken) {
        UserInfo user = currentUserContext.requireUser(userEmail, authToken);

        DepartmentResponse response = responseRepository.findById(responseId)
                .orElseThrow(() -> new ResourceNotFoundException("Response not found"));

        AuditRecommendation recommendation = response.getRecommendation();

        if (!PermissionUtil.isDirectorForRec(user, recommendation)) {
            throw new BusinessRuleException("Only the responsible director can return this response.");
        }
        AuditRecommendation.WorkflowStatus ws = recommendation.getWorkflowStatus();
        if (ws != AuditRecommendation.WorkflowStatus.SUBMITTED_FOR_VALIDATION
                && ws != AuditRecommendation.WorkflowStatus.AUDITOR_VALIDATED
                && ws != AuditRecommendation.WorkflowStatus.PROPOSED_TO_DIRECTOR) {
            throw new BusinessRuleException("This response is not awaiting director validation.");
        }

        response.setStatus(DepartmentResponse.ResponseStatus.RETURNED_TO_DEPARTMENT);
        clearAuditorVerdict(response);
        clearDirectorVerdict(response);

        recommendation.setWorkflowStatus(AuditRecommendation.WorkflowStatus.RETURNED_BY_DIRECTOR);
        recommendation.setAuditorReturnComment(comment);
        recommendation.setDirectorComment(comment);

        response = responseRepository.save(response);
        recommendationRepository.save(recommendation);

        notificationService.notifyDepartmentOfReturn(recommendation, comment, authToken);

        return mapToResponse(response);
    }

    @Transactional(readOnly = true)
    public DepartmentResponseResponse getResponseByRecommendationId(Long recommendationId, String userEmail, String authToken) {
        UserInfo user = currentUserContext.requireUser(userEmail, authToken);

        AuditRecommendation recommendation = recommendationRepository.findById(recommendationId)
                .orElseThrow(() -> new ResourceNotFoundException("Recommendation not found"));

        if (!PermissionUtil.canViewRecommendation(user, recommendation)) {
            throw new BusinessRuleException("You do not have permission to view this response");
        }

        List<DepartmentResponse> responses = responseRepository.findByRecommendationId(recommendationId);
        if (responses.isEmpty()) {
            return null;
        }

        DepartmentResponse response = responses.stream()
                .max(Comparator.comparing(DepartmentResponse::getId))
                .orElse(null);
        return mapToResponse(response);
    }

    @Transactional(readOnly = true)
    public List<DepartmentResponseResponse> getPendingResponses(String userEmail, String authToken) {
        UserInfo user = currentUserContext.requireUser(userEmail, authToken);

        if (!PermissionUtil.canUploadOrEditRecommendations(user)) {
            throw new BusinessRuleException("Only auditors can view pending responses");
        }

        return responseRepository.findByStatus(DepartmentResponse.ResponseStatus.SUBMITTED_TO_AUDITOR)
                .stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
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

    private DepartmentResponseResponse mapToResponse(DepartmentResponse response) {
        DepartmentResponseResponse res = new DepartmentResponseResponse();
        res.setId(response.getId());
        res.setRecommendationId(response.getRecommendation() != null ? response.getRecommendation().getId() : null);
        res.setRecommendationNumber(response.getRecommendation() != null
                ? response.getRecommendation().getRecommendationNumber() : null);
        res.setImplementationActivities(response.getImplementationActivities());
        res.setPersonCarriedOut(response.getPersonCarriedOut());
        res.setDescription(response.getDescription());
        res.setComment(response.getComment());
        res.setSubmittedByEmail(response.getSubmittedByEmail());
        res.setSubmittedByName(response.getSubmittedByName());
        res.setSubmittedAt(response.getSubmittedAt());
        res.setStatus(response.getStatus() != null ? response.getStatus().name() : null);
        res.setCreatedAt(response.getCreatedAt());
        res.setUpdatedAt(response.getUpdatedAt());
        res.setAuditorVerdict(response.getAuditorVerdict() != null ? response.getAuditorVerdict().name() : null);
        res.setAuditorComment(response.getAuditorComment());
        res.setAuditorValidatedBy(response.getAuditorValidatedBy());
        res.setAuditorValidatedAt(response.getAuditorValidatedAt());
        res.setDirectorVerdict(response.getDirectorVerdict() != null ? response.getDirectorVerdict().name() : null);
        res.setDirectorComment(response.getDirectorComment());
        res.setDirectorValidatedBy(response.getDirectorValidatedBy());
        res.setDirectorValidatedAt(response.getDirectorValidatedAt());
        return res;
    }
}