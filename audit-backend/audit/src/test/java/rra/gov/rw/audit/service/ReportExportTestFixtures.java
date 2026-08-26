package rra.gov.rw.audit.service;

import rra.gov.rw.audit.dto.AuditRecommendationResponse;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

final class ReportExportTestFixtures {

    static final String USER_EMAIL = "report.owner@rra.gov.rw";

    private ReportExportTestFixtures() {
    }

    static List<AuditRecommendationResponse> recommendations() {
        return List.of(
                AuditRecommendationResponse.builder()
                        .id(1L)
                        .recommendationNumber("REC-001")
                        .auditEngagementTitle("Identity and access management")
                        .findingTitle("Access review overdue")
                        .recommendation("Complete the quarterly access review")
                        .recommendationType("IA")
                        .responsibleDepartment("Information Technology")
                        .implementationStatus("IN_PROGRESS")
                        .initialDeadline(LocalDate.of(2099, 3, 1))
                        .deadline(LocalDate.of(2099, 3, 31))
                        .createdAt(LocalDateTime.of(2026, 1, 10, 9, 0))
                        .uploadedAt(LocalDateTime.of(2026, 1, 11, 9, 0))
                        .submittedAt(LocalDateTime.of(2026, 1, 12, 9, 0))
                        .dispatchedAt(LocalDateTime.of(2026, 1, 13, 9, 0))
                        .build(),
                AuditRecommendationResponse.builder()
                        .id(2L)
                        .recommendationNumber("REC-002")
                        .auditEngagementTitle("Privileged access management")
                        .findingTitle("Dormant privileged accounts")
                        .recommendation("Reconcile privileged accounts")
                        .recommendationType("EA")
                        .responsibleDepartment("Finance")
                        .implementationStatus("FULLY_IMPLEMENTED")
                        .initialDeadline(LocalDate.of(2026, 5, 1))
                        .deadline(LocalDate.of(2026, 5, 31))
                        .actualImplementationDate(LocalDate.of(2026, 5, 20))
                        .createdAt(LocalDateTime.of(2026, 2, 10, 9, 0))
                        .uploadedAt(LocalDateTime.of(2026, 2, 11, 9, 0))
                        .submittedAt(LocalDateTime.of(2026, 2, 12, 9, 0))
                        .dispatchedAt(LocalDateTime.of(2026, 2, 13, 9, 0))
                        .build()
        );
    }
}
