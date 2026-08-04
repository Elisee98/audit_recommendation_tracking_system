package auca.ac.rw.audit.service;

import auca.ac.rw.audit.dto.DashboardStatsResponse;
import auca.ac.rw.audit.model.AuditRecommendation;
import auca.ac.rw.audit.model.Role;
import auca.ac.rw.audit.model.User;
import auca.ac.rw.audit.repository.AuditRecommendationRepository;
import auca.ac.rw.audit.repository.UserRepository;
import auca.ac.rw.audit.util.PermissionUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DashboardService {
    private final AuditRecommendationRepository auditRecommendationRepository;
    private final UserRepository userRepository;

    public DashboardStatsResponse getDashboardStats(String department, String userEmail) {
        User user = (userEmail != null && !userEmail.isBlank())
                ? userRepository.findByEmail(userEmail).orElse(null)
                : null;

        List<AuditRecommendation> base;
        if (department != null && !department.isEmpty()) {
            base = auditRecommendationRepository.findByResponsibleDepartment(department);
        } else {
            base = auditRecommendationRepository.findAll();
        }

        if (user != null) {
            // Departmental staff (auditees) must not see pre-dispatch recommendations or their
            // workflow-stage counts — only records that have officially been dispatched to their department.
            if (user.getRole() == Role.DEPARTMENTAL_STAFF) {
                base = base.stream().filter(PermissionUtil::isDispatched).collect(Collectors.toList());
            } else if (user.getRole() == Role.DIRECTOR_IA || user.getRole() == Role.INTERNAL_AUDITOR) {
                base = base.stream().filter(PermissionUtil::isIAEARecommendation).collect(Collectors.toList());
            } else if (user.getRole() == Role.TEAM_LEADER_QMS || user.getRole() == Role.QMS_AUDITOR) {
                base = base.stream().filter(PermissionUtil::isQmsRecommendation).collect(Collectors.toList());
            } else if (user.getRole() == Role.DEPARTMENTAL_STAFF) {
                // Auditees must not see recommendations (or their status) before the director dispatches them.
                base = base.stream()
                        .filter(r -> r.getDispatchedAt() != null)
                        .filter(r -> user.getDepartment() != null
                                && r.getResponsibleDepartment() != null
                                && user.getDepartment().trim().equalsIgnoreCase(r.getResponsibleDepartment().trim()))
                        .collect(Collectors.toList());
            }
        }

        long totalRecommendations = base.size();
        long pending = base.stream()
                .filter(r -> r.getImplementationStatus() == AuditRecommendation.ImplementationStatus.PENDING)
                .count();
        long inProgress = base.stream()
                .filter(r -> r.getImplementationStatus() == AuditRecommendation.ImplementationStatus.IN_PROGRESS)
                .count();
        long completed = base.stream()
                .filter(r -> r.getImplementationStatus() == AuditRecommendation.ImplementationStatus.FULLY_IMPLEMENTED)
                .count();

        LocalDate today = LocalDate.now();
        long overdue = base.stream()
                .filter(rec -> rec.getImplementationStatus() != AuditRecommendation.ImplementationStatus.FULLY_IMPLEMENTED
                        && rec.getDeadline() != null
                        && rec.getDeadline().isBefore(today))
                .count();

        // Workflow statuses that mean a department has submitted a response at least once.
        // submittedAt was not stamped by old code, so use status as a fallback for existing records.
        Set<AuditRecommendation.WorkflowStatus> deptSubmittedStatuses = EnumSet.of(
                AuditRecommendation.WorkflowStatus.SUBMITTED_FOR_VALIDATION,
                AuditRecommendation.WorkflowStatus.RETURNED_BY_AUDITOR,
                AuditRecommendation.WorkflowStatus.PROPOSED_TO_DIRECTOR,
                AuditRecommendation.WorkflowStatus.RETURNED_TO_AUDITOR,
                AuditRecommendation.WorkflowStatus.VALIDATED_BY_DIRECTOR
        );

        long uploaded = base.stream().filter(r -> r.getUploadedAt() != null).count();
        long submitted = base.stream()
                .filter(r -> r.getSubmittedAt() != null || deptSubmittedStatuses.contains(r.getWorkflowStatus()))
                .count();
        long validated = base.stream().filter(r -> r.getValidatedAt() != null).count();

        return new DashboardStatsResponse(
                totalRecommendations,
                pending,
                inProgress,
                completed,
                overdue,
                uploaded,
                submitted,
                validated
        );
    }
}
