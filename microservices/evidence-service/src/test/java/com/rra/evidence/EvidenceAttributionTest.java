package com.rra.evidence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import java.nio.file.Path;
import java.util.Collections;

import com.rra.evidence.client.NotificationClient;
import com.rra.evidence.model.Evidence;
import com.rra.evidence.repository.EvidenceRepository;
import com.rra.evidence.service.EvidenceService;
import com.rra.evidence.service.FileSecurityScanService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * Evidence rows must record who uploaded them. The uploader's role is what
 * separates the auditee's "Evidence of Implementation" from the auditor's
 * "Appendix" — without it every file was grouped as auditee evidence.
 */
class EvidenceAttributionTest {

    @TempDir
    Path storage;

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void linkedUploadRecordsDepartmentAndRole() throws Exception {
        Evidence saved = uploadAs("DEPARTMENTAL_STAFF", "Human Resource (HR)", null);

        assertThat(saved.getSubmitterDepartment()).isEqualTo("Human Resource (HR)");
        assertThat(saved.getUploadedByRole()).isEqualTo("DEPARTMENTAL_STAFF");
    }

    @Test
    void explicitRoleHeaderWinsOverTheAuthenticatedPrincipal() throws Exception {
        Evidence saved = uploadAs("DEPARTMENTAL_STAFF", "Human Resource (HR)", "INTERNAL_AUDITOR");

        assertThat(saved.getUploadedByRole()).isEqualTo("INTERNAL_AUDITOR");
    }

    @Test
    void auditorUploadIsRecordedAsAuditor() throws Exception {
        Evidence saved = uploadAs("INTERNAL_AUDITOR", "Internal Audit", null);

        assertThat(saved.getUploadedByRole()).isEqualTo("INTERNAL_AUDITOR");
    }

    @Test
    void missingDepartmentStaysNullRatherThanBeingGuessed() throws Exception {
        Evidence saved = uploadAs("INTERNAL_AUDITOR", null, null);

        assertThat(saved.getSubmitterDepartment()).isNull();
        assertThat(saved.getUploadedByRole()).isEqualTo("INTERNAL_AUDITOR");
    }

    private Evidence uploadAs(String role, String department, String explicitRole) throws Exception {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                "user@example.com", null,
                Collections.singletonList(new SimpleGrantedAuthority("ROLE_" + role))));

        EvidenceRepository repository = Mockito.mock(EvidenceRepository.class);
        when(repository.save(any(Evidence.class))).thenAnswer(invocation -> invocation.getArgument(0));

        EvidenceService service = new EvidenceService(repository, new FileSecurityScanService(),
                Mockito.mock(NotificationClient.class), storage.toString());

        MockMultipartFile file = new MockMultipartFile("file", "proof.pdf", "application/pdf", "pdf".getBytes());
        service.upload(file, 22L, "Reconciliation report", "user@example.com",
                null, department, explicitRole);

        ArgumentCaptor<Evidence> captor = ArgumentCaptor.forClass(Evidence.class);
        Mockito.verify(repository).save(captor.capture());
        return captor.getValue();
    }
}
