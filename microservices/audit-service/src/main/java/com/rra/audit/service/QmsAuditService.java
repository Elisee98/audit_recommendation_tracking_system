package com.rra.audit.service;

import java.util.List;

import com.rra.audit.dto.AuditRecommendationRequest;
import com.rra.audit.dto.AuditRecommendationResponse;
import com.rra.audit.dto.BulkAuditRecommendationRequest;
import com.rra.audit.dto.BulkAuditRecommendationResponse;
import com.rra.audit.exception.BusinessRuleException;
import com.rra.audit.model.AuditRecommendation;
import com.rra.audit.model.UserInfo;
import com.rra.audit.repository.AuditRecommendationRepository;
import com.rra.audit.util.PermissionUtil;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class QmsAuditService {

    private final AuditRecommendationService recommendationService;
    private final AuditRecommendationRepository repository;
    private final AuditRecommendationEntityMapper mapper;
    private final CurrentUserContext currentUserContext;

    public QmsAuditService(AuditRecommendationService recommendationService,
                           AuditRecommendationRepository repository,
                           AuditRecommendationEntityMapper mapper,
                           CurrentUserContext currentUserContext) {
        this.recommendationService = recommendationService;
        this.repository = repository;
        this.mapper = mapper;
        this.currentUserContext = currentUserContext;
    }

    @Transactional(readOnly = true)
    public List<AuditRecommendationResponse> list(String userEmail, String authToken) {
        UserInfo user = currentUserContext.requireUser(userEmail, authToken);
        return repository.findAll().stream()
                .filter(this::isQms)
                .filter(recommendation -> canSee(user, recommendation))
                .map(mapper::mapToResponse)
                .toList();
    }

    public AuditRecommendationResponse create(AuditRecommendationRequest request,
                                              String userEmail, String authToken) {
        if (request.getRecommendationType() == null
                || !request.getRecommendationType().startsWith("QMS")) {
            throw new BusinessRuleException("Invalid recommendation type for QMS audit");
        }
        return recommendationService.createRecommendation(request, userEmail, authToken);
    }

    public BulkAuditRecommendationResponse createBulk(BulkAuditRecommendationRequest request,
                                                       String userEmail, String authToken) {
        if (request.getRecommendations() == null || request.getRecommendations().stream()
                .anyMatch(item -> item.getRecommendationType() == null
                        || !item.getRecommendationType().startsWith("QMS"))) {
            throw new BusinessRuleException("All recommendations must be QMS type");
        }
        return recommendationService.createBulkRecommendations(request, userEmail, authToken);
    }

    private boolean isQms(AuditRecommendation recommendation) {
        return PermissionUtil.isQmsRecommendation(recommendation);
    }

    private boolean canSee(UserInfo user, AuditRecommendation recommendation) {
        if (PermissionUtil.canUploadOrEditRecommendations(user)
                || PermissionUtil.isQMSTeamLeader(user)) return true;
        if (PermissionUtil.isDepartmentalUser(user)) {
            return user.getDepartment() != null
                    && user.getDepartment().equalsIgnoreCase(recommendation.getResponsibleDepartment())
                    && recommendation.getDispatchedAt() != null;
        }
        return user.getDepartment() != null
                && user.getDepartment().equalsIgnoreCase(recommendation.getResponsibleDepartment());
    }
}
