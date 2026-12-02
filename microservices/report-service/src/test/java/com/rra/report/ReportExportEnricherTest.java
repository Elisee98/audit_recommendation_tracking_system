package com.rra.report;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import com.rra.report.client.DepartmentResponseClient;
import com.rra.report.client.EvidenceClient;
import com.rra.report.client.UserLookupClient;
import com.rra.report.dto.AuditRecommendationProjection;
import com.rra.report.dto.DepartmentResponseProjection;
import com.rra.report.dto.EvidenceProjection;
import com.rra.report.service.ReportExportEnricher;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

class ReportExportEnricherTest {

    @Test
    void enrichesLatestEvidenceResponseAndNamesForExcelRows() {
        DepartmentResponseClient responseClient = Mockito.mock(DepartmentResponseClient.class);
        EvidenceClient evidenceClient = Mockito.mock(EvidenceClient.class);
        UserLookupClient userLookupClient = Mockito.mock(UserLookupClient.class);
        ReportExportEnricher enricher =
                new ReportExportEnricher(responseClient, evidenceClient, userLookupClient);

        AuditRecommendationProjection recommendation = new AuditRecommendationProjection();
        recommendation.setId(42L);
        recommendation.setResponsibleDepartment("Finance Department");
        recommendation.setAssignedAuditorEmails("auditor.one@example.com, auditor.two@example.com");

        DepartmentResponseProjection response = new DepartmentResponseProjection();
        response.setComment("Evidence submitted by the department.");
        response.setSubmittedAt(LocalDateTime.of(2026, 11, 30, 14, 30));
        when(responseClient.findLatestByRecommendationId(42L, "Bearer token")).thenReturn(response);

        EvidenceProjection earlierEvidence = new EvidenceProjection();
        earlierEvidence.setUploadedAt("2026-11-29T10:15:00");
        EvidenceProjection latestEvidence = new EvidenceProjection();
        latestEvidence.setUploadedAt("2026-11-30T11:45:00");
        when(evidenceClient.findByRecommendationId(42L, "Bearer token"))
                .thenReturn(List.of(earlierEvidence, latestEvidence));

        when(userLookupClient.findUsersByRoleForExport("COMMISSIONER", "Bearer token"))
                .thenReturn(List.of(Map.of("department", "Finance Department", "fullName", "Commissioner One")));
        when(userLookupClient.findUsersByRoleForExport("ASSISTANT_COMMISSIONER", "Bearer token"))
                .thenReturn(List.of(Map.of("department", "Finance Department", "fullName", "Assistant Commissioner Two")));
        when(userLookupClient.findByEmailForExport("auditor.one@example.com", "Bearer token"))
                .thenReturn(Map.of("fullName", "Auditor One"));
        when(userLookupClient.findByEmailForExport("auditor.two@example.com", "Bearer token"))
                .thenReturn(Map.of("fullName", "Auditor Two"));

        enricher.enrich(List.of(recommendation), "Bearer token");

        assertEquals("Evidence submitted by the department.", recommendation.getDepartmentResponseComment());
        assertEquals(LocalDateTime.of(2026, 11, 30, 14, 30),
                recommendation.getDepartmentResponseSubmittedAt());
        assertEquals(LocalDateTime.of(2026, 11, 30, 11, 45), recommendation.getDateOfReception());
        assertEquals("Commissioner One, Assistant Commissioner Two", recommendation.getDepartmentHeadNames());
        assertEquals("Auditor One, Auditor Two", recommendation.getAssignedAuditorNames());
        verify(responseClient).findLatestByRecommendationId(42L, "Bearer token");
    }
}
