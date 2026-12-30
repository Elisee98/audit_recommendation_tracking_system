package com.rra.ops.controller;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import com.rra.ops.dto.BackupRequest;
import com.rra.ops.dto.BackupResponse;
import com.rra.ops.model.Backup;
import com.rra.common.security.CurrentUser;
import com.rra.ops.security.OpsAccessPolicy;
import com.rra.ops.service.BackupService;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Backup REST contract — matches the monolith {@code BackupController}
 * ({@code /api/backups/**}) with the legacy {@code /api/backup/**} prefix and
 * {@code /run} kept as aliases. Every endpoint is ADMIN-only.
 */
@RestController
@RequestMapping({"/api/backups", "/api/backup"})
public class BackupController {

    private final BackupService backupService;
    private final OpsAccessPolicy accessPolicy;

    public BackupController(BackupService backupService, OpsAccessPolicy accessPolicy) {
        this.backupService = backupService;
        this.accessPolicy = accessPolicy;
    }

    private String formatFileSize(long bytes) {
        if (bytes < 1024) return bytes + " B";
        if (bytes < 1024 * 1024) return String.format("%.2f KB", bytes / 1024.0);
        if (bytes < 1024 * 1024 * 1024) return String.format("%.2f MB", bytes / (1024.0 * 1024.0));
        return String.format("%.2f GB", bytes / (1024.0 * 1024.0 * 1024.0));
    }

    private BackupResponse mapToResponse(Backup backup) {
        BackupResponse response = new BackupResponse();
        response.setId(backup.getId());
        response.setDatabaseName(backup.getDatabaseName());
        response.setBackupFileName(backup.getBackupFileName());
        response.setBackupFilePath(backup.getBackupFilePath());
        response.setFileSizeBytes(backup.getFileSizeBytes());
        response.setFileSizeFormatted(backup.getFileSizeBytes() != null ? formatFileSize(backup.getFileSizeBytes()) : "N/A");
        response.setBackupType(backup.getBackupType() != null ? backup.getBackupType().name() : null);
        response.setStatus(backup.getStatus() != null ? backup.getStatus().name() : null);
        response.setCreatedAt(backup.getCreatedAt());
        response.setCreatedBy(backup.getCreatedBy());
        response.setDescription(backup.getDescription());
        response.setRestoredAt(backup.getRestoredAt());
        response.setRestoredBy(backup.getRestoredBy());
        response.setErrorMessage(backup.getErrorMessage());
        return response;
    }

    private Backup.BackupType resolveType(String raw) {
        if (raw != null) {
            try {
                return Backup.BackupType.valueOf(raw.toUpperCase());
            } catch (IllegalArgumentException ignored) {
                // fall through to MANUAL, same as the monolith
            }
        }
        return Backup.BackupType.MANUAL;
    }

    /** Create a backup (manual, or an ops-only alias on {@code /run}). */
    @PostMapping({"", "/run"})
    public ResponseEntity<BackupResponse> createBackup(
            @RequestBody(required = false) BackupRequest request,
            @CurrentUser String userEmail) {
        accessPolicy.requireAdmin();

        BackupRequest body = request != null ? request : new BackupRequest();
        String databaseName = body.getDatabaseName();
        Backup backup = backupService.createBackup(
                resolveType(body.getBackupType()),
                userEmail,
                body.getDescription(),
                databaseName);

        return ResponseEntity.status(HttpStatus.CREATED).body(mapToResponse(backup));
    }

    @GetMapping
    public ResponseEntity<List<BackupResponse>> getAllBackups(@CurrentUser String userEmail) {
        accessPolicy.requireAdmin();
        return ResponseEntity.ok(toResponses(backupService.getAllBackups()));
    }

    /** Alias kept for legacy ops clients. */
    @GetMapping("/all")
    public ResponseEntity<List<BackupResponse>> getAllBackupsAlias(@CurrentUser String userEmail) {
        return getAllBackups(userEmail);
    }

    @GetMapping("/databases")
    public ResponseEntity<List<String>> getAvailableDatabases(@CurrentUser String userEmail) {
        accessPolicy.requireAdmin();
        return ResponseEntity.ok(backupService.listAvailableDatabases());
    }

    @GetMapping("/{id}")
    public ResponseEntity<BackupResponse> getBackupById(
            @PathVariable Long id,
            @CurrentUser String userEmail) {
        accessPolicy.requireAdmin();
        return ResponseEntity.ok(mapToResponse(backupService.getBackupById(id)));
    }

    @GetMapping("/{id}/download")
    public ResponseEntity<InputStreamResource> downloadBackup(
            @PathVariable Long id,
            @CurrentUser String userEmail) throws IOException {
        accessPolicy.requireAdmin();

        Backup backup = backupService.getBackupById(id);
        InputStream inputStream = backupService.getBackupFileStream(id);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_OCTET_STREAM);
        headers.setContentDispositionFormData("attachment", backup.getBackupFileName());

        return ResponseEntity.ok()
                .headers(headers)
                .body(new InputStreamResource(inputStream));
    }

    @PostMapping("/{id}/restore")
    public ResponseEntity<Map<String, String>> restoreBackup(
            @PathVariable Long id,
            @CurrentUser String userEmail) {
        accessPolicy.requireAdmin();

        backupService.restoreBackup(id, userEmail);
        return ResponseEntity.ok(Map.of("message", "Backup restored successfully"));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Map<String, String>> deleteBackup(
            @PathVariable Long id,
            @CurrentUser String userEmail) {
        accessPolicy.requireAdmin();

        backupService.deleteBackup(id);
        return ResponseEntity.ok(Map.of("message", "Backup deleted successfully"));
    }

    private List<BackupResponse> toResponses(List<Backup> backups) {
        return backups.stream().map(this::mapToResponse).collect(Collectors.toList());
    }
}