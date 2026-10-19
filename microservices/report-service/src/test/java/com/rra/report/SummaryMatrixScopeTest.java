package com.rra.report;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import com.rra.report.dto.AuditRecommendationProjection;
import com.rra.report.dto.SummaryMatrixResponse;
import com.rra.report.service.SummaryMatrixService;
import org.junit.jupiter.api.Test;

/** Role scoping + dedupe, reusing the shared fixtures. */
class SummaryMatrixScopeTest {

    @Test
    void unitDirectorSeesOnlyOwnUnit() {
        List<AuditRecommendationProjection> data = List.of(
                SummaryMatrixServiceTest.rec(1L, "IA", "NOT_IMPLEMENTED", "Finance Department (FIND)",
                        "Treasury Unit", LocalDateTime.of(2026, 1, 5, 10, 0)),
                SummaryMatrixServiceTest.rec(2L, "IA", "FULLY_IMPLEMENTED", "Finance Department (FIND)",
                        "Other Unit", LocalDateTime.of(2026, 1, 5, 10, 0)));
        SummaryMatrixService svc = SummaryMatrixServiceTest.serviceFor("DIRECTOR", data,
                Map.of("department", "Finance Department (FIND)", "subUnit", "Treasury Unit"));
        SummaryMatrixResponse resp = svc.build(null, null, "director@rra.gov.rw", "tok",
                "Finance Department (FIND)");
        assertTrue(resp.getScope().startsWith("UNIT:"));
        var consolidated = resp.getSections().stream()
                .filter(s -> "CONSOLIDATED".equals(s.getKey())).findFirst().orElseThrow();
        assertEquals(1, consolidated.getTotal().getTnr());
        assertEquals(1, consolidated.getTotal().getNi());
    }

    @Test
    void qmsLeaderSeesOnlyQms() {
        List<AuditRecommendationProjection> data = List.of(
                SummaryMatrixServiceTest.rec(1L, "QMS_IA", "IN_PROGRESS", "Finance Department (FIND)",
                        "Treasury Unit", LocalDateTime.of(2026, 1, 5, 10, 0)),
                SummaryMatrixServiceTest.rec(2L, "IA", "NOT_IMPLEMENTED", "Finance Department (FIND)",
                        "Treasury Unit", LocalDateTime.of(2026, 1, 5, 10, 0)));
        SummaryMatrixService svc = SummaryMatrixServiceTest.serviceFor("TEAM_LEADER_QMS", data, null);
        SummaryMatrixResponse resp = svc.build(null, null, "qms@rra.gov.rw", "tok", null);
        assertEquals("QMS", resp.getScope());
        assertEquals(2, resp.getSections().size());
        assertEquals(1, resp.getSections().get(0).getTotal().getTnr());
    }

    @Test
    void unauthorizedRoleDenied() {
        SummaryMatrixService svc = SummaryMatrixServiceTest.serviceFor("DEPARTMENTAL_STAFF", List.of(), null);
        assertThrows(org.springframework.security.access.AccessDeniedException.class, () ->
                svc.build(null, null, "staff@rra.gov.rw", "tok", null));
    }

    @Test
    void assistantCommissionerAndCommissionerDenied() {
        for (String role : List.of("ASSISTANT_COMMISSIONER", "COMMISSIONER")) {
            SummaryMatrixService svc = SummaryMatrixServiceTest.serviceFor(role, List.of(),
                    Map.of("department", "Finance Department (FIND)", "subUnit", "Treasury Unit"));
            assertThrows(org.springframework.security.access.AccessDeniedException.class, () ->
                    svc.build(null, null, "senior@rra.gov.rw", "tok", "Finance Department (FIND)"),
                    role + " must not access the Summary Matrix");
        }
    }

    @Test
    void unitDirectorWithoutResolvedUnitFailsClosed() {
        // auth-service lookup returned nothing -> no trusted subUnit -> denied, not org-wide.
        SummaryMatrixService svc = SummaryMatrixServiceTest.serviceFor("DIRECTOR", List.of(
                SummaryMatrixServiceTest.rec(1L, "IA", "NOT_IMPLEMENTED", "Finance Department (FIND)",
                        "Treasury Unit", LocalDateTime.of(2026, 1, 5, 10, 0))), null);
        assertThrows(org.springframework.security.access.AccessDeniedException.class, () ->
                svc.build(null, null, "director@rra.gov.rw", "tok", "Finance Department (FIND)"));
    }

    @Test
    void consolidatedDoesNotDoubleCount() {
        AuditRecommendationProjection r = SummaryMatrixServiceTest.rec(9L, "OAG", "FULLY_IMPLEMENTED",
                "Finance Department (FIND)", "Treasury Unit", LocalDateTime.of(2026, 1, 5, 10, 0));
        SummaryMatrixService svc = SummaryMatrixServiceTest.serviceFor("DIRECTOR_IA", List.of(r, r), null);
        SummaryMatrixResponse resp = svc.build(null, null, "u@rra.gov.rw", "tok", null);
        var consolidated = resp.getSections().stream()
                .filter(s -> "CONSOLIDATED".equals(s.getKey())).findFirst().orElseThrow();
        assertEquals(1, consolidated.getTotal().getTnr());
    }
}
