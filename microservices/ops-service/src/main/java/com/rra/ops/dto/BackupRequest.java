package com.rra.ops.dto;

/**
 * Create-backup request. Matches the monolith {@link BackupRequest} contract
 * ({@code backupType} + {@code description}) and optionally targets a specific
 * service database; when omitted, the default is the ops-service own database.
 */
public class BackupRequest {

    private String backupType;
    private String description;
    private String databaseName;

    public String getBackupType() { return backupType; }
    public void setBackupType(String backupType) { this.backupType = backupType; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getDatabaseName() { return databaseName; }
    public void setDatabaseName(String databaseName) { this.databaseName = databaseName; }
}