package com.rra.ops;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import com.rra.ops.exception.BusinessRuleException;
import com.rra.ops.model.Backup;
import com.rra.ops.model.Backup.BackupStatus;
import com.rra.ops.model.Backup.BackupType;
import com.rra.ops.process.BackupCommandResult;
import com.rra.ops.process.BackupCommandRunner;
import com.rra.ops.repository.BackupRepository;
import com.rra.ops.service.BackupService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;

class BackupServiceTest {

    @TempDir
    Path storage;

    private BackupRepository repository;
    private BackupCommandRunner runner;
    private BackupService service;

    @BeforeEach
    void setUp() {
        repository = mock(BackupRepository.class);
        runner = mock(BackupCommandRunner.class);
        service = new BackupService(repository, runner,
                "jdbc:postgresql://127.0.0.1:5432/ops_db",
                "arts_app", "secret", storage.toString(), 30, "", "ops_db,auth_db", 7);
        when(repository.findAllByOrderByCreatedAtDesc()).thenReturn(List.of());
        when(repository.save(any(Backup.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    private void createFileAt(String filePath) throws Exception {
        Path path = Path.of(filePath);
        Files.createDirectories(path.getParent());
        Files.writeString(path, "dump-sql");
    }

    @Test
    void successfulBackupMarksCompletedAndWritesFile() throws Exception {
        when(repository.save(any(Backup.class))).thenAnswer(invocation -> {
            Backup backup = invocation.getArgument(0);
            if (backup.getStatus() == BackupStatus.IN_PROGRESS) {
                createFileAt(backup.getBackupFilePath());
            }
            return backup;
        });
        when(runner.execute(any(), any())).thenReturn(new BackupCommandResult(0, "", false));

        Backup result = service.createBackup(BackupType.MANUAL, "admin@rra.gov.rw", "monthly", null);

        assertEquals(BackupStatus.COMPLETED, result.getStatus());
        assertEquals("ops_db", result.getDatabaseName());
        assertEquals("admin@rra.gov.rw", result.getCreatedBy());
        assertNotNull(result.getFileSizeBytes());
        assertTrue(result.getBackupFileName().startsWith("backup_ops_db_"));
        assertTrue(Files.exists(Path.of(result.getBackupFilePath())));
        verify(repository, never()).delete(any(Backup.class));
    }

    @Test
    void failedBackupThrowsAndMarksFailed() {
        when(runner.execute(any(), any())).thenReturn(new BackupCommandResult(1, "connection refused", false));

        assertThrows(BusinessRuleException.class,
                () -> service.createBackup(BackupType.MANUAL, "admin@rra.gov.rw", null, null));

        ArgumentCaptor<Backup> captor = ArgumentCaptor.forClass(Backup.class);
        verify(repository, org.mockito.Mockito.atLeast(2)).save(captor.capture());
        assertEquals(BackupStatus.FAILED, captor.getValue().getStatus());
    }

    @Test
    void timedOutBackupThrowsAndMarksFailed() {
        when(runner.execute(any(), any())).thenReturn(new BackupCommandResult(-1, "", true));

        assertThrows(BusinessRuleException.class,
                () -> service.createBackup(BackupType.MANUAL, "admin@rra.gov.rw", null, null));

        ArgumentCaptor<Backup> captor = ArgumentCaptor.forClass(Backup.class);
        verify(repository, org.mockito.Mockito.atLeast(2)).save(captor.capture());
        assertEquals(BackupStatus.FAILED, captor.getValue().getStatus());
    }

    @Test
    void unknownDatabaseIsRejected() {
        assertThrows(BusinessRuleException.class,
                () -> service.createBackup(BackupType.MANUAL, "admin@rra.gov.rw", null, "unknown_db"));
        verify(runner, never()).execute(any(), any());
    }

    @Test
    void restoreSuccessRecordsRestoreAuditTrail() throws Exception {
        Backup backup = new Backup();
        backup.setId(7L);
        backup.setDatabaseName("ops_db");
        backup.setBackupFileName("backup_ops_db.sql");
        backup.setBackupFilePath("backup_ops_db_2026.sql");
        backup.setStatus(BackupStatus.COMPLETED);
        createFileAt(storage.resolve("backup_ops_db_2026.sql").toString());

        when(repository.findById(7L)).thenReturn(Optional.of(backup));
        when(runner.execute(any(), any())).thenReturn(new BackupCommandResult(0, "", false));

        service.restoreBackup(7L, "admin@rra.gov.rw");

        ArgumentCaptor<Backup> captor = ArgumentCaptor.forClass(Backup.class);
        verify(repository).save(captor.capture());
        Backup saved = captor.getValue();
        assertEquals(BackupStatus.RESTORED, saved.getStatus());
        assertNotNull(saved.getRestoredAt());
        assertEquals("admin@rra.gov.rw", saved.getRestoredBy());
    }

    @Test
    void restoreFromFailedBackupIsRejected() {
        Backup backup = new Backup();
        backup.setId(7L);
        backup.setStatus(BackupStatus.FAILED);
        when(repository.findById(7L)).thenReturn(Optional.of(backup));

        assertThrows(BusinessRuleException.class, () -> service.restoreBackup(7L, "admin@rra.gov.rw"));
        verify(runner, never()).execute(any(), any());
    }

    @Test
    void restoreWithMissingFileThrows() {
        Backup backup = new Backup();
        backup.setId(7L);
        backup.setStatus(BackupStatus.COMPLETED);
        backup.setBackupFilePath("does-not-exist.sql");
        when(repository.findById(7L)).thenReturn(Optional.of(backup));

        assertThrows(com.rra.ops.exception.ResourceNotFoundException.class, () -> service.restoreBackup(7L, "admin@rra.gov.rw"));
        verify(runner, never()).execute(any(), any());
    }

    @Test
    void deleteRemovesFileAndRecord() throws Exception {
        Backup backup = new Backup();
        backup.setId(7L);
        backup.setBackupFilePath("to-delete.sql");
        Path file = storage.resolve("to-delete.sql");
        createFileAt(file.toString());

        when(repository.findById(7L)).thenReturn(Optional.of(backup));

        service.deleteBackup(7L);

        assertTrue(!Files.exists(file));
        verify(repository).delete(backup);
    }

    @Test
    void cleanupRemovesOldNonRestoredKeepsRestoredAndRecent() throws Exception {
        Backup oldCompleted = new Backup();
        oldCompleted.setId(1L);
        oldCompleted.setBackupFilePath("old-completed.sql");
        oldCompleted.setStatus(BackupStatus.COMPLETED);
        oldCompleted.setCreatedAt(LocalDateTime.now().minusDays(40));
        createFileAt(storage.resolve("old-completed.sql").toString());

        Backup oldRestored = new Backup();
        oldRestored.setId(2L);
        oldRestored.setBackupFilePath("old-restored.sql");
        oldRestored.setStatus(BackupStatus.RESTORED);
        oldRestored.setCreatedAt(LocalDateTime.now().minusDays(40));
        createFileAt(storage.resolve("old-restored.sql").toString());

        Backup recent = new Backup();
        recent.setId(3L);
        recent.setBackupFilePath("recent.sql");
        recent.setStatus(BackupStatus.COMPLETED);
        recent.setCreatedAt(LocalDateTime.now().minusDays(1));
        createFileAt(storage.resolve("recent.sql").toString());

        when(repository.findAllByOrderByCreatedAtDesc()).thenReturn(List.of(oldCompleted, oldRestored, recent));
        when(repository.findById(1L)).thenReturn(Optional.of(oldCompleted));

        // Trigger cleanup via a successful backup.
        when(repository.save(any(Backup.class))).thenAnswer(invocation -> {
            Backup b = invocation.getArgument(0);
            if (b.getStatus() == BackupStatus.IN_PROGRESS) {
                createFileAt(b.getBackupFilePath());
            }
            return b;
        });
        when(runner.execute(any(), any())).thenReturn(new BackupCommandResult(0, "", false));

        service.createBackup(BackupType.SCHEDULED, "SYSTEM", "daily", null);

        assertTrue(!Files.exists(storage.resolve("old-completed.sql")));
        assertTrue(Files.exists(storage.resolve("old-restored.sql")));
        assertTrue(Files.exists(storage.resolve("recent.sql")));
        verify(repository).delete(oldCompleted);
    }

    @Test
    void scheduledBackupCreatesScheduledSystemEntry() throws Exception {
        when(repository.save(any(Backup.class))).thenAnswer(invocation -> {
            Backup b = invocation.getArgument(0);
            if (b.getStatus() == BackupStatus.IN_PROGRESS) {
                createFileAt(b.getBackupFilePath());
            }
            return b;
        });
        when(runner.execute(any(), any())).thenReturn(new BackupCommandResult(0, "", false));

        service.scheduledBackup();

        ArgumentCaptor<Backup> captor = ArgumentCaptor.forClass(Backup.class);
        verify(repository, org.mockito.Mockito.atLeast(2)).save(captor.capture());
        Backup saved = captor.getAllValues().stream()
                .filter(b -> b.getStatus() == BackupStatus.COMPLETED)
                .findFirst()
                .orElseThrow();
        assertEquals(BackupType.SCHEDULED, saved.getBackupType());
        assertEquals("SYSTEM", saved.getCreatedBy());
        assertEquals("Automated daily backup", saved.getDescription());
        verify(repository, never()).delete(any(Backup.class));
    }

    @Test
    void crossDatabaseBackupTargetsOwnContainerHost() throws Exception {
        when(repository.save(any(Backup.class))).thenAnswer(invocation -> {
            Backup b = invocation.getArgument(0);
            if (b.getStatus() == BackupStatus.IN_PROGRESS) {
                createFileAt(b.getBackupFilePath());
            }
            return b;
        });
        when(runner.execute(any(), any())).thenReturn(new BackupCommandResult(0, "", false));

        Backup result = service.createBackup(BackupType.MANUAL, "admin@rra.gov.rw", "cross-db", "auth_db");

        assertEquals("auth_db", result.getDatabaseName());
        ArgumentCaptor<List<String>> commandCaptor = ArgumentCaptor.forClass(List.class);
        verify(runner).execute(commandCaptor.capture(), any());
        List<String> command = commandCaptor.getValue();
        int hostIndex = command.indexOf("-h") + 1;
        // auth_db lives on db-auth, NOT on the ops-service's own host (127.0.0.1 in tests).
        assertEquals("db-auth", command.get(hostIndex));
    }

    @Test
    void failedBackupStoresErrorMessageForUi() {
        when(runner.execute(any(), any())).thenReturn(new BackupCommandResult(1, "connection refused", false));

        assertThrows(BusinessRuleException.class,
                () -> service.createBackup(BackupType.MANUAL, "admin@rra.gov.rw", null, null));

        ArgumentCaptor<Backup> captor = ArgumentCaptor.forClass(Backup.class);
        verify(repository, org.mockito.Mockito.atLeast(2)).save(captor.capture());
        Backup saved = captor.getValue();
        assertEquals(BackupStatus.FAILED, saved.getStatus());
        assertNotNull(saved.getErrorMessage());
        assertTrue(saved.getErrorMessage().contains("exit code 1"));
        assertTrue(saved.getErrorMessage().contains("connection refused"));
    }

    @Test
    void retentionKeepsRecentFailuresButPurgesOldOnes() throws Exception {
        Backup oldFailed = new Backup();
        oldFailed.setId(1L);
        oldFailed.setBackupFilePath("old-failed.sql");
        oldFailed.setStatus(BackupStatus.FAILED);
        oldFailed.setCreatedAt(LocalDateTime.now().minusDays(40));
        createFileAt(storage.resolve("old-failed.sql").toString());

        Backup recentFailed = new Backup();
        recentFailed.setId(2L);
        recentFailed.setBackupFilePath("recent-failed.sql");
        recentFailed.setStatus(BackupStatus.FAILED);
        recentFailed.setCreatedAt(LocalDateTime.now().minusDays(2));
        createFileAt(storage.resolve("recent-failed.sql").toString());

        Backup oldCompleted = new Backup();
        oldCompleted.setId(3L);
        oldCompleted.setBackupFilePath("old-completed.sql");
        oldCompleted.setStatus(BackupStatus.COMPLETED);
        oldCompleted.setCreatedAt(LocalDateTime.now().minusDays(40));
        createFileAt(storage.resolve("old-completed.sql").toString());

        when(repository.findAllByOrderByCreatedAtDesc()).thenReturn(List.of(oldFailed, recentFailed, oldCompleted));
        when(repository.findById(1L)).thenReturn(Optional.of(oldFailed));
        when(repository.findById(3L)).thenReturn(Optional.of(oldCompleted));

        // Standalone sweep — no successful backup needed.
        service.scheduledRetentionCleanup();

        assertTrue(!Files.exists(storage.resolve("old-failed.sql")));
        assertTrue(Files.exists(storage.resolve("recent-failed.sql")));
        assertTrue(!Files.exists(storage.resolve("old-completed.sql")));
        verify(repository).delete(oldFailed);
        verify(repository).delete(oldCompleted);
        verify(repository, never()).delete(recentFailed);
    }
}