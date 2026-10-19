package com.rra.evidence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.Map;

import com.rra.evidence.controller.EvidenceController;
import com.rra.evidence.dto.EvidenceResponse;
import com.rra.evidence.logging.GlobalExceptionHandler;
import com.rra.common.security.CurrentUserArgumentResolver;
import com.rra.evidence.security.EvidenceAccessPolicy;
import com.rra.evidence.service.EvidenceService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/**
 * Permission matrix for evidence endpoints: role x endpoint x status through
 * the real EvidenceAccessPolicy and GlobalExceptionHandler.
 */
class EvidenceControllerSecurityTest {

    private MockMvc mockMvc;
    private EvidenceService service;

    @BeforeEach
    void setUp() {
        service = mock(EvidenceService.class);
        EvidenceController controller = new EvidenceController(service, new EvidenceAccessPolicy());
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
                "staff@rra.gov.rw", null, Collections.singleton(authority));
        SecurityContextHolder.getContext().setAuthentication(auth);
    }

    private EvidenceResponse evidenceBy(String uploadedBy) {
        EvidenceResponse evidence = new EvidenceResponse();
        evidence.setId(7L);
        evidence.setUploadedBy(uploadedBy);
        evidence.setSubmitterDepartment("Revenue");
        evidence.setUploadedAt(LocalDateTime.now().toString());
        return evidence;
    }

    @Test
    void departmentStaffCannotListAllEvidence() throws Exception {
        authenticate("DEPARTMENTAL_STAFF");
        mockMvc.perform(get("/api/evidence").header("X-User-Email", "staff@rra.gov.rw"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("FORBIDDEN"));
    }

    @Test
    void departmentStaffCannotListStandaloneQueue() throws Exception {
        authenticate("DEPARTMENTAL_STAFF");
        mockMvc.perform(get("/api/evidence/standalone").header("X-User-Email", "staff@rra.gov.rw"))
                .andExpect(status().isForbidden());
    }

    @Test
    void departmentStaffCannotAccessPendingQueue() throws Exception {
        authenticate("DEPARTMENTAL_STAFF");
        mockMvc.perform(get("/api/evidence/standalone/pending").header("X-User-Email", "staff@rra.gov.rw"))
                .andExpect(status().isForbidden());
    }

    @Test
    void departmentStaffCannotViewOthersEvidence() throws Exception {
        authenticate("DEPARTMENTAL_STAFF");
        when(service.findById(7L)).thenReturn(evidenceBy("other@rra.gov.rw"));
        mockMvc.perform(get("/api/evidence/id/7").header("X-User-Email", "staff@rra.gov.rw"))
                .andExpect(status().isForbidden());
    }

    @Test
    void departmentStaffCanViewOwnEvidence() throws Exception {
        authenticate("DEPARTMENTAL_STAFF");
        when(service.findById(7L)).thenReturn(evidenceBy("staff@rra.gov.rw"));
        mockMvc.perform(get("/api/evidence/id/7").header("X-User-Email", "staff@rra.gov.rw"))
                .andExpect(status().isOk());
    }

    @Test
    void departmentStaffCannotDownloadOthersEvidence() throws Exception {
        authenticate("DEPARTMENTAL_STAFF");
        when(service.findById(7L)).thenReturn(evidenceBy("other@rra.gov.rw"));
        mockMvc.perform(get("/api/evidence/7/download").header("X-User-Email", "staff@rra.gov.rw"))
                .andExpect(status().isForbidden());
    }

    @Test
    void departmentStaffCannotDeleteOthersEvidence() throws Exception {
        authenticate("DEPARTMENTAL_STAFF");
        doThrow(new AccessDeniedException("You do not have permission to delete this evidence"))
                .when(service).delete(anyLong(), anyString());
        mockMvc.perform(delete("/api/evidence/7").header("X-User-Email", "staff@rra.gov.rw"))
                .andExpect(status().isForbidden());
    }

    @Test
    void auditorCanListAllEvidence() throws Exception {
        authenticate("INTERNAL_AUDITOR");
        when(service.findAll()).thenReturn(java.util.List.of());
        mockMvc.perform(get("/api/evidence").header("X-User-Email", "auditor@rra.gov.rw"))
                .andExpect(status().isOk());
    }

    @Test
    void auditorCanListPendingStandalone() throws Exception {
        authenticate("QMS_AUDITOR");
        when(service.findPendingForAuditor()).thenReturn(java.util.List.of());
        mockMvc.perform(get("/api/evidence/standalone/pending").header("X-User-Email", "auditor@rra.gov.rw"))
                .andExpect(status().isOk());
    }

    @Test
    void directorIAHasPrivilegedEvidenceAccess() throws Exception {
        authenticate("DIRECTOR_IA");
        when(service.findStandalone()).thenReturn(java.util.List.of());
        mockMvc.perform(get("/api/evidence/standalone").header("X-User-Email", "director@rra.gov.rw"))
                .andExpect(status().isOk());
    }

    @Test
    void unauthenticatedCannotListAllEvidence() throws Exception {
        mockMvc.perform(get("/api/evidence").header("X-User-Email", "staff@rra.gov.rw"))
                .andExpect(status().isForbidden());
    }

    @Test
    void departmentStaffCanUploadMultipleEvidenceFiles() throws Exception {
        authenticate("DEPARTMENTAL_STAFF");
        when(service.uploadMultiple(any(), anyLong(), any(), anyString(), any(), any(), any()))
                .thenReturn(Map.of("uploaded", java.util.List.of(), "rejected", java.util.List.of()));

        mockMvc.perform(multipart("/api/evidence/22/upload-multiple")
                        .file(new MockMultipartFile("files", "a.pdf", "application/pdf", "a".getBytes()))
                        .file(new MockMultipartFile("files", "b.png", "image/png", "b".getBytes()))
                        .header("X-User-Email", "staff@rra.gov.rw"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.uploaded").isArray())
                .andExpect(jsonPath("$.rejected").isArray());

        verify(service).uploadMultiple(any(), eq(22L), any(), eq("staff@rra.gov.rw"), any(), any(), any());
    }

    // ── policy semantics ──

    @Test
    void standaloneEvidenceVisibleToSameDepartment() {
        authenticate("DEPARTMENTAL_STAFF");
        assertThat(new EvidenceAccessPolicy().canView("staff@rra.gov.rw", "colleague@rra.gov.rw",
                "Revenue", "Revenue")).isTrue();
    }

    @Test
    void standaloneEvidenceNotVisibleAcrossDepartments() {
        authenticate("DEPARTMENTAL_STAFF");
        assertThat(new EvidenceAccessPolicy().canView("staff@rra.gov.rw", "colleague@rra.gov.rw",
                "Revenue", "Customs")).isFalse();
    }

    @Test
    void auditorCanViewAnyEvidence() {
        authenticate("INTERNAL_AUDITOR");
        assertThat(new EvidenceAccessPolicy().canView("auditor@rra.gov.rw", "someone@rra.gov.rw",
                null, "Customs")).isTrue();
    }
}