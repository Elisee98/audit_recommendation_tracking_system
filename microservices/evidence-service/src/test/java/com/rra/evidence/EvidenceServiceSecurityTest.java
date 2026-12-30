package com.rra.evidence;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

import com.rra.evidence.model.Evidence;
import com.rra.evidence.client.NotificationClient;
import com.rra.evidence.repository.EvidenceRepository;
import com.rra.evidence.service.EvidenceService;
import com.rra.evidence.service.FileSecurityScanService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mockito;
import org.springframework.security.access.AccessDeniedException;

class EvidenceServiceSecurityTest {

    @TempDir
    Path storage;

    @Test
    void uploaderDeleteRemovesStoredFile() throws Exception {
        EvidenceRepository repository = Mockito.mock(EvidenceRepository.class);
        Evidence evidence = new Evidence();
        evidence.setUploadedBy("owner@example.com");
        evidence.setFilePath("stored.pdf");
        Path storedFile = storage.resolve("stored.pdf");
        Files.writeString(storedFile, "evidence");
        when(repository.findById(7L)).thenReturn(Optional.of(evidence));
        when(repository.save(any(Evidence.class))).thenAnswer(invocation -> invocation.getArgument(0));

        EvidenceService service = new EvidenceService(repository, new FileSecurityScanService(),
            Mockito.mock(NotificationClient.class), storage.toString());
        service.delete(7L, "owner@example.com");

        assertFalse(Files.exists(storedFile));
    }

    @Test
    void anotherUserCannotDeleteEvidence() {
        EvidenceRepository repository = Mockito.mock(EvidenceRepository.class);
        Evidence evidence = new Evidence();
        evidence.setUploadedBy("owner@example.com");
        when(repository.findById(7L)).thenReturn(Optional.of(evidence));

        EvidenceService service = new EvidenceService(repository, new FileSecurityScanService(),
            Mockito.mock(NotificationClient.class), storage.toString());

        assertThrows(AccessDeniedException.class, () -> service.delete(7L, "other@example.com"));
    }
}
