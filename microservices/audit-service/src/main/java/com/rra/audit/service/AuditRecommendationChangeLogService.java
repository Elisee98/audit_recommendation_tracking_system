package com.rra.audit.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

import com.rra.audit.dto.ChangeLogResponse;
import com.rra.audit.exception.ResourceNotFoundException;
import com.rra.audit.model.AdministrativeChangeLog;
import com.rra.audit.model.AuditRecommendation;
import com.rra.audit.model.AuditRecommendationChangeLog;
import com.rra.audit.model.UserInfo;
import com.rra.audit.repository.AdministrativeChangeLogRepository;
import com.rra.audit.repository.AuditRecommendationChangeLogRepository;
import com.rra.audit.repository.AuditRecommendationRepository;
import com.rra.audit.util.PermissionUtil;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class AuditRecommendationChangeLogService {

    private final AuditRecommendationRepository auditRecommendationRepository;
    private final CurrentUserContext currentUserContext;
    private final AuditRecommendationChangeLogRepository changeLogRepository;
    private final AdministrativeChangeLogRepository adminChangeLogRepository;

    public AuditRecommendationChangeLogService(AuditRecommendationRepository auditRecommendationRepository,
                                               CurrentUserContext currentUserContext,
                                               AuditRecommendationChangeLogRepository changeLogRepository,
                                               AdministrativeChangeLogRepository adminChangeLogRepository) {
        this.auditRecommendationRepository = auditRecommendationRepository;
        this.currentUserContext = currentUserContext;
        this.changeLogRepository = changeLogRepository;
        this.adminChangeLogRepository = adminChangeLogRepository;
    }

    public void logChange(AuditRecommendation recommendation, UserInfo user,
                          AuditRecommendationChangeLog.ChangeType changeType,
                          String oldValue, String newValue, String fieldName, String justification) {
        AuditRecommendationChangeLog log = new AuditRecommendationChangeLog();
        log.setRecommendation(recommendation);
        log.setChangedByEmail(user.getEmail());
        log.setChangedByName(user.getUserId());
        log.setChangeType(changeType);
        log.setFieldName(fieldName);
        log.setOldValue(oldValue);
        log.setNewValue(newValue);
        log.setJustification(justification);
        changeLogRepository.save(log);
    }

    public void logAdminDeadlineChange(UserInfo user, AuditRecommendation recommendation,
                                       LocalDate oldDeadline, LocalDate newDeadline, String reason) {
        AdministrativeChangeLog adminLog = new AdministrativeChangeLog();
        adminLog.setAdminUserEmail(user.getEmail());
        adminLog.setAdminUserName(user.getUserId());
        adminLog.setChangedAt(LocalDateTime.now());
        adminLog.setActionType("DEADLINE_MODIFIED");
        adminLog.setTargetType("AUDIT_RECOMMENDATION");
        adminLog.setTargetId(recommendation.getId());
        adminLog.setTargetIdentifier(recommendation.getRecommendationNumber());
        adminLog.setFieldName("deadline");
        adminLog.setOldValue(oldDeadline != null ? oldDeadline.toString() : null);
        adminLog.setNewValue(newDeadline.toString());
        adminLog.setDescription(reason != null ? reason : "Deadline modified by auditor");
        adminChangeLogRepository.save(adminLog);
    }

    @Transactional(readOnly = true)
    public List<ChangeLogResponse> getChangeLogs(Long recommendationId, String userEmail, String authToken) {
        AuditRecommendation recommendation = auditRecommendationRepository.findById(recommendationId)
                .orElseThrow(() -> new ResourceNotFoundException("Recommendation not found with id: " + recommendationId));

        UserInfo user = currentUserContext.requireUser(userEmail, authToken);

        if (!PermissionUtil.canViewRecommendation(user, recommendation)) {
            throw new AccessDeniedException("You do not have permission to view change logs for this recommendation");
        }

        List<AuditRecommendationChangeLog> logs = changeLogRepository.findByRecommendationIdOrderByChangedAtDesc(recommendationId);

        return logs.stream()
                .map(this::mapToChangeLogResponse)
                .collect(Collectors.toList());
    }

    private ChangeLogResponse mapToChangeLogResponse(AuditRecommendationChangeLog log) {
        return new ChangeLogResponse(
                log.getId(),
                log.getRecommendation() != null ? log.getRecommendation().getId() : null,
                log.getChangedByEmail(),
                log.getChangedByName(),
                log.getChangedAt(),
                log.getChangeType() != null ? log.getChangeType().name() : null,
                log.getFieldName(),
                log.getOldValue(),
                log.getNewValue(),
                log.getJustification());
    }
}