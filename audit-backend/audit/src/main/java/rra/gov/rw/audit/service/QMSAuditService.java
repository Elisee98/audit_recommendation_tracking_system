package rra.gov.rw.audit.service;

import rra.gov.rw.audit.dto.AuditRecommendationRequest;
import rra.gov.rw.audit.dto.AuditRecommendationResponse;
import rra.gov.rw.audit.dto.BulkAuditRecommendationRequest;
import rra.gov.rw.audit.dto.BulkAuditRecommendationResponse;
import rra.gov.rw.audit.exception.BusinessRuleException;
import rra.gov.rw.audit.exception.ResourceNotFoundException;
import rra.gov.rw.audit.model.AuditRecommendation;
import rra.gov.rw.audit.model.User;
import rra.gov.rw.audit.repository.AuditRecommendationRepository;
import rra.gov.rw.audit.repository.UserRepository;
import rra.gov.rw.audit.util.PermissionUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class QMSAuditService {
    private final AuditRecommendationService auditRecommendationService;
    private final AuditRecommendationRepository auditRecommendationRepository;
    private final UserRepository userRepository;

    /**
     * Get all QMS audit recommendations (QMS/IA and QMS/EA types)
     */
    @Transactional(readOnly = true)
    public List<AuditRecommendationResponse> getAllQMSRecommendations(String userEmail) {
        User user = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        List<AuditRecommendation> recommendations;

        // If user can upload/edit recommendations or is QMS team leader, they see all QMS recommendations
        if (PermissionUtil.canUploadOrEditRecommendations(user) || PermissionUtil.isQMSTeamLeader(user)) {
            recommendations = auditRecommendationRepository.findAll().stream()
                    .filter(rec -> isQMSRecommendation(rec))
                    .collect(Collectors.toList());
        } else if (PermissionUtil.isDepartmentalUser(user)) {
            // Departmental staff only see their department's dispatched QMS recommendations
            recommendations = auditRecommendationRepository.findByResponsibleDepartmentAndDispatchedAtIsNotNull(user.getDepartment()).stream()
                    .filter(rec -> isQMSRecommendation(rec))
                    .collect(Collectors.toList());
        } else {
            recommendations = auditRecommendationRepository.findByResponsibleDepartment(user.getDepartment()).stream()
                    .filter(rec -> isQMSRecommendation(rec))
                    .collect(Collectors.toList());
        }

        return recommendations.stream()
                .map(rec -> auditRecommendationService.mapToResponse(rec))
                .collect(Collectors.toList());
    }

    /**
     * Get all Internal Audit recommendations (IA and EA types)
     */
    @Transactional(readOnly = true)
    public List<AuditRecommendationResponse> getAllInternalAuditRecommendations(String userEmail) {
        User user = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        List<AuditRecommendation> recommendations;

        // If user can upload/edit recommendations, they see all IA recommendations
        if (PermissionUtil.canUploadOrEditRecommendations(user)) {
            recommendations = auditRecommendationRepository.findAll().stream()
                    .filter(rec -> isInternalAuditRecommendation(rec))
                    .collect(Collectors.toList());
        } else if (PermissionUtil.isDepartmentalUser(user)) {
            // Departmental staff only see their department's dispatched IA recommendations
            recommendations = auditRecommendationRepository.findByResponsibleDepartmentAndDispatchedAtIsNotNull(user.getDepartment()).stream()
                    .filter(rec -> isInternalAuditRecommendation(rec))
                    .collect(Collectors.toList());
        } else {
            recommendations = auditRecommendationRepository.findByResponsibleDepartment(user.getDepartment()).stream()
                    .filter(rec -> isInternalAuditRecommendation(rec))
                    .collect(Collectors.toList());
        }

        return recommendations.stream()
                .map(rec -> auditRecommendationService.mapToResponse(rec))
                .collect(Collectors.toList());
    }

    /**
     * Get External Audit recommendations (EA type only)
     */
    @Transactional(readOnly = true)
    public List<AuditRecommendationResponse> getAllExternalAuditRecommendations(String userEmail) {
        User user = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        List<AuditRecommendation> recommendations;

        // If user can upload/edit recommendations, they see all EA recommendations
        if (PermissionUtil.canUploadOrEditRecommendations(user)) {
            recommendations = auditRecommendationRepository.findAll().stream()
                    .filter(rec -> isExternalAuditRecommendation(rec))
                    .collect(Collectors.toList());
        } else if (PermissionUtil.isDepartmentalUser(user)) {
            // Departmental staff only see their department's dispatched EA recommendations
            recommendations = auditRecommendationRepository.findByResponsibleDepartmentAndDispatchedAtIsNotNull(user.getDepartment()).stream()
                    .filter(rec -> isExternalAuditRecommendation(rec))
                    .collect(Collectors.toList());
        } else {
            recommendations = auditRecommendationRepository.findByResponsibleDepartment(user.getDepartment()).stream()
                    .filter(rec -> isExternalAuditRecommendation(rec))
                    .collect(Collectors.toList());
        }

        return recommendations.stream()
                .map(rec -> auditRecommendationService.mapToResponse(rec))
                .collect(Collectors.toList());
    }

    /**
     * Create QMS audit recommendation
     */
    @Transactional
    public AuditRecommendationResponse createQMSRecommendation(AuditRecommendationRequest request, String userEmail) {
        // Ensure recommendation type is QMS
        if (!request.getRecommendationType().startsWith("QMS")) {
            throw new BusinessRuleException("Invalid recommendation type for QMS audit");
        }
        return auditRecommendationService.createRecommendation(request, userEmail);
    }

    /**
     * Create bulk QMS recommendations
     */
    @Transactional
    public BulkAuditRecommendationResponse createBulkQMSRecommendations(BulkAuditRecommendationRequest request, String userEmail) {
        // Validate all recommendations are QMS type
        for (AuditRecommendationRequest rec : request.getRecommendations()) {
            if (!rec.getRecommendationType().startsWith("QMS")) {
                throw new BusinessRuleException("All recommendations must be QMS type");
            }
        }
        return auditRecommendationService.createBulkRecommendations(request, userEmail);
    }

    private boolean isQMSRecommendation(AuditRecommendation rec) {
        if (rec.getRecommendationType() == null) return false;
        String type = rec.getRecommendationType().name();
        return type.equals("QMS_IA") || type.equals("QMS_EA");
    }

    private boolean isInternalAuditRecommendation(AuditRecommendation rec) {
        if (rec.getRecommendationType() == null) return false;
        String type = rec.getRecommendationType().name();
        return type.equals("IA") || type.equals("EA");
    }

    private boolean isExternalAuditRecommendation(AuditRecommendation rec) {
        if (rec.getRecommendationType() == null) return false;
        String type = rec.getRecommendationType().name();
        return type.equals("EA") || type.equals("QMS_EA");
    }
}
