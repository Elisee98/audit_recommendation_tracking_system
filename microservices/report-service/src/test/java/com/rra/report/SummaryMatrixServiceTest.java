package com.rra.report;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import com.rra.report.client.AuditClient;
import com.rra.report.client.UserLookupClient;
import com.rra.report.dto.AuditRecommendationProjection;
import com.rra.report.dto.SummaryMatrixResponse;
import com.rra.report.security.ReportAccessPolicy;
import com.rra.report.service.SummaryMatrixService;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

/** Selectable period + math for the Summary Matrix. */
class SummaryMatrixServiceTest {

    static AuditRecommendationProjection rec(Long id, String type, String impl, String dept,
                                             String unit, LocalDateTime created) {
        AuditRecommendationProjection r = new AuditRecommendationProjection();
        r.setId(id);
        r.setRecommendationType(type);
        r.setImplementationStatus(impl);
        r.setWorkflowStatus("");
        r.setResponsibleDepartment(dept);
        r.setResponsibleUnit(unit);
        r.setCreatedAt(created);
        r.setUploadedAt(created);
        return r;
    }

    static SummaryMatrixService serviceFor(String role, List<AuditRecommendationProjection> data,
                                          Map<String, Object> user) {
        AuditClient auditClient = Mockito.mock(AuditClient.class);
        Mockito.when(auditClient.fetchAll(Mockito.any())).thenReturn(data);
        UserLookupClient userLookup = Mockito.mock(UserLookupClient.class);
        Mockito.when(userLookup.findByEmail(Mockito.any(), Mockito.any())).thenReturn(user);
        ReportAccessPolicy policy = new ReportAccessPolicy() {
            @Override public void requireSummaryMatrixAccess() {
                if (!List.of("DIRECTOR_IA", "DIRECTOR", "TEAM_LEADER_QMS").contains(role)) {
                    throw new org.springframework.security.access.AccessDeniedException("denied");
                }
            }
            @Override public boolean isDirectorIa() { return "DIRECTOR_IA".equals(role); }
            @Override public boolean isTeamLeaderQms() { return "TEAM_LEADER_QMS".equals(role); }
            @Override public boolean isUnitScopedLeader() { return "DIRECTOR".equals(role); }
        };
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("u@rra.gov.rw", null,
                        List.of(new SimpleGrantedAuthority("ROLE_" + role))));
        try {
            return new SummaryMatrixService(auditClient, userLookup, policy);
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    @Test
    void invalidRangeRejected() {
        SummaryMatrixService svc = serviceFor("DIRECTOR_IA", List.of(), null);
        assertThrows(IllegalArgumentException.class, () ->
                svc.build(LocalDate.of(2026, 6, 30), LocalDate.of(2025, 7, 1), "u@rra.gov.rw", "tok", null));
    }

    @Test
    void periodBoundariesInclusiveAndMathCorrect() {
        LocalDateTime inStart = LocalDateTime.of(2025, 7, 1, 10, 0);
        LocalDateTime inEnd = LocalDateTime.of(2026, 6, 30, 10, 0);
        LocalDateTime out = LocalDateTime.of(2026, 7, 1, 10, 0);
        List<AuditRecommendationProjection> data = List.of(
                rec(1L, "IA", "FULLY_IMPLEMENTED", "Finance Department (FIND)", "Treasury Unit", inStart),
                rec(2L, "IA", "IN_PROGRESS", "Finance Department (FIND)", "Treasury Unit", inEnd),
                rec(3L, "IA", "NOT_IMPLEMENTED", "Finance Department (FIND)", "Treasury Unit", out));
        SummaryMatrixService svc = serviceFor("DIRECTOR_IA", data, null);
        SummaryMatrixResponse resp = svc.build(
                LocalDate.of(2025, 7, 1), LocalDate.of(2026, 6, 30), "u@rra.gov.rw", "tok", null);
        var internal = resp.getSections().stream().filter(s -> "INTERNAL".equals(s.getKey())).findFirst().orElseThrow();
        assertEquals(2, internal.getTotal().getTnr());
        assertEquals(1, internal.getTotal().getFi());
        assertEquals(1, internal.getTotal().getPi());
        assertEquals(1, internal.getTotal().getCPlusD());
        assertEquals(50.0, internal.getTotal().getPctFi());
        assertEquals(50.0, internal.getTotal().getPctCPlusD());
    }

    @Test
    void emptyPeriodShowsZeroTotals() {
        SummaryMatrixService svc = serviceFor("DIRECTOR_IA", List.of(), null);
        SummaryMatrixResponse resp = svc.build(
                LocalDate.of(2030, 1, 1), LocalDate.of(2030, 12, 31), "u@rra.gov.rw", "tok", null);
        for (var section : resp.getSections()) {
            assertEquals(0, section.getTotal().getTnr());
            assertEquals(0.0, section.getTotal().getPctCPlusD());
        }
    }
}
