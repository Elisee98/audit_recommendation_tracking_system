package com.rra.ops.dto;

import java.time.LocalDateTime;

/**
 * Backup response. Shape matches the monolith {@code BackupResponse} so the
 * frozen frontend keeps working; {@code databaseName} is an ops-service superset.
 */
public class BackupResponse {

    private Long id;
    private String databaseName;
    private String backupFileName;
    private String backupFilePath;
    private Long fileSizeBytes;
    private String fileSizeFormatted;
    private String backupType;
    private String status;
    private LocalDateTime createdAt;
    private String createdBy;
    private String description;
    private LocalDateTime restoredAt;
    private String restoredBy;
    /** Populated only for FAILED backups; why the dump failed (exit code + stderr). */
    private String errorMessage;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getDatabaseName() { return databaseName; }
    public void setDatabaseName(String databaseName) { this.databaseName = databaseName; }

    public String getBackupFileName() { return backupFileName; }
    public void setBackupFileName(String backupFileName) { this.backupFileName = backupFileName; }

    public String getBackupFilePath() { return backupFilePath; }
    public void setBackupFilePath(String backupFilePath) { this.backupFilePath = backupFilePath; }

    public Long getFileSizeBytes() { return fileSizeBytes; }
    public void setFileSizeBytes(Long fileSizeBytes) { this.fileSizeBytes = fileSizeBytes; }

    public String getFileSizeFormatted() { return fileSizeFormatted; }
    public void setFileSizeFormatted(String fileSizeFormatted) { this.fileSizeFormatted = fileSizeFormatted; }

    public String getBackupType() { return backupType; }
    public void setBackupType(String backupType) { this.backupType = backupType; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public String getCreatedBy() { return createdBy; }
    public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public LocalDateTime getRestoredAt() { return restoredAt; }
    public void setRestoredAt(LocalDateTime restoredAt) { this.restoredAt = restoredAt; }

    public String getRestoredBy() { return restoredBy; }
    public void setRestoredBy(String restoredBy) { this.restoredBy = restoredBy; }

    public String getErrorMessage() { return errorMessage; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
}