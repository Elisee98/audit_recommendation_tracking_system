package com.rra.evidence;

import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import com.rra.evidence.client.NotificationClient;
import com.rra.evidence.model.Evidence;
import com.rra.evidence.repository.EvidenceRepository;
import com.rra.evidence.service.EvidenceService;
import com.rra.evidence.service.FileSecurityScanService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;

/**
 * Batch-upload notification contract: ONE notification per submission,
 * regardless of how many files were uploaded (the old path notified once per
 * file and flooded recipients of a single multi-file submission).
 */
class EvidenceUploadBatchNotificationTest {

    @TempDir
    Path storage;

    private EvidenceRepository repository;
    private NotificationClient notificationClient;
    private EvidenceService service;

    @BeforeEach
    void setUp() {
        repository = mock(EvidenceRepository.class);
        notificationClient = mock(NotificationClient.class);
        when(repository.save(org.mockito.ArgumentMatchers.any(Evidence.class)))
                .thenAnswer(invocation -> {
                    Evidence ev = invocation.getArgument(0);
                    if (ev.getId() == null) ev.setId(7L);
                    return ev;
                });
        service = new EvidenceService(repository, new FileSecurityScanService(),
                notificationClient, storage.toString());
    }

    private static MockMultipartFile file(String name) {
        return new MockMultipartFile("files", name, "application/pdf", "content".getBytes());
    }

    @Test
    void multiFileUploadNotifiesOnceWithoutPerFileDuplicates() throws Exception {
        Map<String, Object> result = service.uploadMultiple(
                new MockMultipartFile[]{file("a.pdf"), file("b.pdf")}, 42L, "description",
                "staff@rra.gov.rw", "Bearer token", "Revenue", "DEPARTMENTAL_STAFF");

        @SuppressWarnings("unchecked")
        List<?> uploaded = (List<?>) result.get("uploaded");
        org.assertj.core.api.Assertions.assertThat(uploaded).hasSize(2);

        // Exactly one notification for the whole submission; multi-file batches
        // carry no single evidence id so the bell routes on recommendationId.
        verify(notificationClient, times(1)).notifyEvidenceUploaded(
                isNull(),
                eq(42L),
                argThat(names -> names != null && names.contains("a.pdf") && names.contains("b.pdf")),
                eq("staff@rra.gov.rw"),
                eq("Bearer token"),
                eq("Revenue"),
                isNull());
    }

    @Test
    void singleFileBatchKeepsItsEvidenceId() throws Exception {
        service.uploadMultiple(
                new MockMultipartFile[]{file("only.pdf")}, 42L, "description",
                "staff@rra.gov.rw", "Bearer token", "Revenue", "DEPARTMENTAL_STAFF");

        verify(notificationClient, times(1)).notifyEvidenceUploaded(
                eq(7L),
                eq(42L),
                eq("only.pdf"),
                eq("staff@rra.gov.rw"),
                eq("Bearer token"),
                eq("Revenue"),
                isNull());
    }
}
