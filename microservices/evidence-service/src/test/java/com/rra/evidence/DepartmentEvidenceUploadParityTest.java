package com.rra.evidence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.file.Path;
import java.util.Collections;

import com.rra.evidence.client.NotificationClient;
import com.rra.evidence.dto.EvidenceResponse;
import com.rra.evidence.model.Evidence;
import com.rra.evidence.repository.EvidenceRepository;
import com.rra.evidence.service.EvidenceService;
import com.rra.evidence.service.FileSecurityScanService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mockito;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * Monolith-parity tests for {@code POST /api/evidence/department/upload}.
 *
 * <p>Derived from the monolith {@code EvidenceService#uploadStandaloneDepartmentEvidence}:
 * the submitting department comes from the verified claim (never the request),
 * only departmental staff may submit, the mandatory fields are enforced, and
 * {@code track} selects the notified audit team.
 */
class DepartmentEvidenceUploadParityTest {

    @TempDir
    Path storage;

    private EvidenceRepository repository;
    private NotificationClient notificationClient;
    private EvidenceService service;

    @BeforeEach
    void setUp() {
        repository = Mockito.mock(EvidenceRepository.class);
        notificationClient = Mockito.mock(NotificationClient.class);
        when(repository.save(any(Evidence.class))).thenAnswer(invocation -> invocation.getArgument(0));
        service = new EvidenceService(repository, new FileSecurityScanService(),
                notificationClient, storage.toString());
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

    private EvidenceResponse submit(String activities, String person, String description,
                                    String track, String department) throws Exception {
        return service.uploadDepartmentEvidence(null, activities, person, description, "noted",
                track, "staff@rra.gov.rw", department, "Bearer test-token");
    }

    @Test
    void auditorCannotSubmitDepartmentEvidence() {
        authenticate("INTERNAL_AUDITOR");
        assertThatThrownBy(() -> submit("activities", "person", "description", "IA", "Revenue"))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("permission to submit department evidence");
    }

    @Test
    void departmentStaffWithoutDepartmentClaimIsRejected() {
        authenticate("DEPARTMENTAL_STAFF");
        assertThatThrownBy(() -> submit("activities", "person", "description", "IA", "  "))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("no department");
    }

    @Test
    void implementationActivitiesAreMandatory() {
        authenticate("DEPARTMENTAL_STAFF");
        assertThatThrownBy(() -> submit("  ", "person", "description", "IA", "Revenue"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Implementation activities are required");
    }

    @Test
    void personCarriedOutIsMandatory() {
        authenticate("DEPARTMENTAL_STAFF");
        assertThatThrownBy(() -> submit("activities", null, "description", "IA", "Revenue"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Person who carried out the finding is required");
    }

    @Test
    void descriptionOrFileIsMandatory() {
        authenticate("DEPARTMENTAL_STAFF");
        assertThatThrownBy(() -> submit("activities", "person", "   ", "IA", "Revenue"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("detail description and/or an evidence file");
    }

    @Test
    void departmentComesFromVerifiedClaimAndValuesAreTrimmed() throws Exception {
        authenticate("DEPARTMENTAL_STAFF");

        EvidenceResponse response = submit("  activities  ", "  person  ", "  detail  ", "IA", "  Revenue  ");

        assertThat(response.getSubmitterDepartment()).isEqualTo("Revenue");
        assertThat(response.getImplementationActivities()).isEqualTo("activities");
        assertThat(response.getPersonCarriedOut()).isEqualTo("person");
        assertThat(response.getDescription()).isEqualTo("detail");
        assertThat(response.getComment()).isEqualTo("noted");
        assertThat(response.getStandalone()).isTrue();
    }

    @Test
    void trackIsForwardedToTheNotificationFanOut() throws Exception {
        authenticate("DEPARTMENTAL_STAFF");

        submit("activities", "person", "description", "QMS", "Revenue");

        verify(notificationClient).notifyStandaloneEvidence(any(), eq("Revenue"),
                eq("staff@rra.gov.rw"), any(), eq("QMS"), eq("Bearer test-token"));
    }

    @Test
    void linkedUploadForwardsDepartmentSoOnlyResponsibleAuditorsAreNotified() throws Exception {
        authenticate("DEPARTMENTAL_STAFF");

        service.upload(null, 42L, "follow-up evidence", "staff@rra.gov.rw", "Bearer test-token", "Revenue");

        verify(notificationClient).notifyEvidenceUploaded(any(), eq(42L), isNull(),
                eq("staff@rra.gov.rw"), eq("Bearer test-token"), eq("Revenue"), isNull());
    }

    @Test
    void linkedUploadWithoutDepartmentKeepsLegacyRoleFanOut() throws Exception {
        authenticate("DEPARTMENTAL_STAFF");

        service.upload(null, 42L, "follow-up evidence", "staff@rra.gov.rw", "Bearer test-token");

        verify(notificationClient).notifyEvidenceUploaded(any(), eq(42L), isNull(),
                eq("staff@rra.gov.rw"), eq("Bearer test-token"), isNull(), isNull());
    }
}