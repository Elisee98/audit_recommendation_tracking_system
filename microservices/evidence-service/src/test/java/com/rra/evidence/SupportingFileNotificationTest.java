package com.rra.evidence;

import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import java.nio.file.Path;

import com.rra.evidence.client.NotificationClient;
import com.rra.evidence.model.SupportingFile;
import com.rra.evidence.repository.SupportingFileRepository;
import com.rra.evidence.service.FileSecurityScanService;
import com.rra.evidence.service.SupportingFileService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * Supporting-file notification contract:
 * one notification per submission (not per file) and NO evidence id — the
 * supporting-file id space differs from evidence ids, so carrying it broke the
 * notification bell's click-through routing.
 */
class SupportingFileNotificationTest {

    @TempDir
    Path storage;

    private SupportingFileRepository repository;
    private NotificationClient notificationClient;
    private SupportingFileService service;

    @BeforeEach
    void setUp() throws Exception {
        repository = mock(SupportingFileRepository.class);
        notificationClient = mock(NotificationClient.class);
        when(repository.save(org.mockito.ArgumentMatchers.any(SupportingFile.class)))
                .thenAnswer(invocation -> {
                    SupportingFile file = invocation.getArgument(0);
                    if (file.getId() == null) ReflectionTestUtils.setField(file, "id", 1L);
                    return file;
                });
        service = new SupportingFileService(repository, mock(FileSecurityScanService.class),
                notificationClient, storage.toString());
    }

    private static MockMultipartFile file(String name) {
        return new MockMultipartFile("files", name, "application/pdf", "content".getBytes());
    }

    @Test
    void multiFileUploadSendsExactlyOneNotificationWithoutEvidenceId() throws Exception {
        service.upload(42L, new MockMultipartFile[]{file("a.pdf"), file("b.pdf")},
                "auditor@rra.gov.rw", "Bearer token");

        verify(notificationClient, times(1)).notifyEvidenceUploaded(
                isNull(),
                eq(42L),
                argThat(summary -> summary != null && summary.contains("a.pdf") && summary.contains("b.pdf")),
                eq("auditor@rra.gov.rw"),
                eq("Bearer token"));
        verifyNoMoreInteractions(notificationClient);
    }

    @Test
    void singleFileUploadStillSendsOneNotificationWithoutEvidenceId() throws Exception {
        service.upload(42L, new MockMultipartFile[]{file("only.pdf")},
                "auditor@rra.gov.rw", "Bearer token");

        verify(notificationClient, times(1)).notifyEvidenceUploaded(
                isNull(),
                eq(42L),
                eq("only.pdf"),
                eq("auditor@rra.gov.rw"),
                eq("Bearer token"));
        verifyNoMoreInteractions(notificationClient);
    }
}
