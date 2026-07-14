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
import java.util.List;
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
            if (user.getRole() == Role.DIRECTOR_IA || user.getRole() == Role.INTERNAL_AUDITOR) {
                base = base.stream().filter(PermissionUtil::isIAEARecommendation).collect(Collectors.toList());
            } else if (user.getRole() == Role.TEAM_LEADER_QMS || user.getRole() == Role.QMS_AUDITOR) {
                base = base.stream().filter(PermissionUtil::isQmsRecommendation).collect(Collectors.toList());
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

        long uploaded = base.stream().filter(r -> r.getUploadedAt() != null).count();
        long submitted = base.stream().filter(r -> r.getSubmittedAt() != null).count();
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
