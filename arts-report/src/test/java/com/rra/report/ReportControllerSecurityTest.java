package com.rra.report;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import java.util.Collections;

import com.rra.report.controller.ReportController;
import com.rra.report.dto.ReportResponse;
import com.rra.report.logging.GlobalExceptionHandler;
import com.rra.report.security.CurrentUserArgumentResolver;
import com.rra.report.security.ReportAccessPolicy;
import com.rra.report.service.ReportService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/**
 * Permission matrix for report endpoints: role x endpoint x status through the
 * real ReportAccessPolicy and GlobalExceptionHandler.
 */
class ReportControllerSecurityTest {

    private MockMvc mockMvc;
    private ReportService reportService;

    @BeforeEach
    void setUp() {
        reportService = mock(ReportService.class);
        ReportController controller = new ReportController(reportService, new ReportAccessPolicy());
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .setCustomArgumentResolvers(new CurrentUserArgumentResolver())
                .build();
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    private static void authenticate(String role) {
        GrantedAuthority authority = new SimpleGrantedAuthority("ROLE_" + role);
        UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
                "audit.staff@rra.gov.rw", null, Collections.singleton(authority));
        SecurityContextHolder.getContext().setAuthentication(auth);
    }

    private ReportResponse reportOwnedBy(String generatedBy) {
        ReportResponse report = new ReportResponse();
        report.setId(7L);
        report.setReportName("Q1 Compliance");
        report.setGeneratedBy(generatedBy);
        report.setGeneratedAt(LocalDateTime.now().toString());
        return report;
    }

    @Test
    void departmentStaffCannotListAllReports() throws Exception {
        authenticate("DEPARTMENTAL_STAFF");
        mockMvc.perform(get("/api/reports/all").header("X-User-Email", "audit.staff@rra.gov.rw"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("FORBIDDEN"));
    }

    @Test
    void departmentStaffCannotViewOthersReport() throws Exception {
        authenticate("DEPARTMENTAL_STAFF");
        when(reportService.findById(7L)).thenReturn(reportOwnedBy("other@rra.gov.rw"));
        mockMvc.perform(get("/api/reports/7").header("X-User-Email", "audit.staff@rra.gov.rw"))
                .andExpect(status().isForbidden());
    }

    @Test
    void departmentStaffCanViewOwnReport() throws Exception {
        authenticate("DEPARTMENTAL_STAFF");
        when(reportService.findById(7L)).thenReturn(reportOwnedBy("audit.staff@rra.gov.rw"));
        mockMvc.perform(get("/api/reports/7").header("X-User-Email", "audit.staff@rra.gov.rw"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reportName").value("Q1 Compliance"));
    }

    @Test
    void departmentStaffCannotDownloadOthersReport() throws Exception {
        authenticate("DEPARTMENTAL_STAFF");
        when(reportService.findById(7L)).thenReturn(reportOwnedBy("other@rra.gov.rw"));
        mockMvc.perform(get("/api/reports/7/download").header("X-User-Email", "audit.staff@rra.gov.rw"))
                .andExpect(status().isForbidden());
    }

    @Test
    void departmentStaffCannotDeleteOthersReport() throws Exception {
        authenticate("DEPARTMENTAL_STAFF");
        when(reportService.findById(7L)).thenReturn(reportOwnedBy("other@rra.gov.rw"));
        mockMvc.perform(delete("/api/reports/7").header("X-User-Email", "audit.staff@rra.gov.rw"))
                .andExpect(status().isForbidden());
    }

    @Test
    void auditorCanListAllReports() throws Exception {
        authenticate("INTERNAL_AUDITOR");
        when(reportService.listAll()).thenReturn(java.util.List.of());
        mockMvc.perform(get("/api/reports/all").header("X-User-Email", "audit@rra.gov.rw"))
                .andExpect(status().isOk());
    }

    @Test
    void adminCanViewOthersReport() throws Exception {
        authenticate("ADMIN");
        when(reportService.findById(7L)).thenReturn(reportOwnedBy("other@rra.gov.rw"));
        mockMvc.perform(get("/api/reports/7").header("X-User-Email", "admin@rra.gov.rw"))
                .andExpect(status().isOk());
    }

    @Test
    void unauthenticatedCannotListAllReports() throws Exception {
        mockMvc.perform(get("/api/reports/all").header("X-User-Email", "audit.staff@rra.gov.rw"))
                .andExpect(status().isForbidden());
    }

    // ── policy semantics (mirrors monolith PermissionUtil.canExportDepartment) ──

    @Test
    void departmentScopedUserIsScoped() {
        authenticate("DEPARTMENTAL_STAFF");
        assertThat(new ReportAccessPolicy().isDepartmentScoped()).isTrue();
    }

    @Test
    void auditorIsNotDepartmentScoped() {
        authenticate("INTERNAL_AUDITOR");
        assertThat(new ReportAccessPolicy().isDepartmentScoped()).isFalse();
    }

    @Test
    void scopedUserCannotExportOtherDepartment() {
        authenticate("DEPARTMENTAL_STAFF");
        ReportAccessPolicy policy = new ReportAccessPolicy();
        assertThat(policy.canExportDepartment("Revenue", "Customs")).isFalse();
        assertThat(policy.canExportDepartment("Revenue", "Revenue")).isTrue();
        assertThat(policy.canExportDepartment(null, "Revenue")).isFalse();
    }

    @Test
    void blankRequestedDepartmentAlwaysAllowed() {
        authenticate("DEPARTMENTAL_STAFF");
        assertThat(new ReportAccessPolicy().canExportDepartment("Revenue", null)).isTrue();
        assertThat(new ReportAccessPolicy().canExportDepartment("Revenue", "  ")).isTrue();
    }

    @Test
    void privilegedAuditorCanExportAnyDepartment() {
        authenticate("QMS_AUDITOR");
        assertThat(new ReportAccessPolicy().canExportDepartment("Revenue", "Customs")).isTrue();
    }
}