package com.rra.ops.service;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.rra.ops.exception.BusinessRuleException;
import com.rra.ops.exception.ResourceNotFoundException;
import com.rra.ops.model.Backup;
import com.rra.ops.model.Backup.BackupStatus;
import com.rra.ops.model.Backup.BackupType;
import com.rra.ops.process.BackupCommandResult;
import com.rra.ops.process.BackupCommandRunner;
import com.rra.ops.repository.BackupRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Backup lifecycle: create (manual/scheduled), list, download, restore, delete,
 * retention cleanup. Ported from the monolith {@code BackupService}; the only
 * divergence is that the target database is resolved per request instead of being
 * fixed to the owning datasource.
 *
 * <p>Not {@code @Transactional} on create/restore because pg_dump/psql run as
 * external processes (same rationale as the monolith); each
 * {@link BackupRepository#save} runs in its own short transaction.
 */
@Service
public class BackupService {

    private static final Logger log = LoggerFactory.getLogger(BackupService.class);

    private final BackupRepository backupRepository;
    private final BackupCommandRunner commandRunner;

    private final String datasourceUrl;
    private final String datasourceUsername;
    private final String datasourcePassword;
    private final String storagePath;
    private final int retentionDays;
    private final String pgBinPath;
    private final String configuredDatabases;
    private final int failedRetentionDays;

    public BackupService(BackupRepository backupRepository,
                         BackupCommandRunner commandRunner,
                         @Value("${spring.datasource.url}") String datasourceUrl,
                         @Value("${spring.datasource.username}") String datasourceUsername,
                         @Value("${spring.datasource.password}") String datasourcePassword,
                         @Value("${backup.storage.path:./uploads/backups}") String storagePath,
                         @Value("${backup.retention.days:30}") int retentionDays,
                         @Value("${backup.pg-bin-path:}") String pgBinPath,
                         @Value("${ops.databases:auth_db,audit_recommendation_db,evidence_db,notification_db,report_db,ops_db}") String configuredDatabases,
                          @Value("${backup.retention.failed-days:7}") int failedRetentionDays) {
        this.backupRepository = backupRepository;
        this.commandRunner = commandRunner;
        this.datasourceUrl = datasourceUrl;
        this.datasourceUsername = datasourceUsername;
        this.datasourcePassword = datasourcePassword;
        this.storagePath = storagePath;
        this.retentionDays = retentionDays;
        this.pgBinPath = pgBinPath;
        this.configuredDatabases = configuredDatabases;
        this.failedRetentionDays = failedRetentionDays;
    }

    // ------------------------------------------------------------------
    // Resolution helpers (ported from the monolith)
    // ------------------------------------------------------------------

    /** Full path to a PostgreSQL binary, honoring {@code backup.pg-bin-path}. */
    private String pgBin(String command) {
        if (pgBinPath != null && !pgBinPath.isBlank()) {
            return Paths.get(pgBinPath.trim(), command).toString();
        }
        return command;
    }

    /** Extract the database name from a JDBC URL. */
    private String extractDatabaseName(String jdbcUrl) {
        String[] parts = jdbcUrl.split("/");
        if (parts.length == 0) {
            return "auditdb";
        }
        String dbPart = parts[parts.length - 1];
        int queryIndex = dbPart.indexOf("?");
        return queryIndex > 0 ? dbPart.substring(0, queryIndex) : dbPart;
    }

    /** Extract host and port from a JDBC URL. */
    private String[] extractHostAndPort(String jdbcUrl) {
        String hostPort = jdbcUrl.replace("jdbc:postgresql://", "");
        int slashIndex = hostPort.indexOf("/");
        if (slashIndex > 0) {
            hostPort = hostPort.substring(0, slashIndex);
        }
        int colonIndex = hostPort.indexOf(":");
        if (colonIndex > 0) {
            return new String[]{hostPort.substring(0, colonIndex), hostPort.substring(colonIndex + 1)};
        }
        return new String[]{hostPort, "5432"};
    }

    /**
     * Resolve the Postgres host/port for a target database.
     *
     * <p>Ops-service talks to several sibling containers (db-auth, db-audit,
     * db-evidence, db-notification, db-report, db-ops) that share credentials
     * but NOT hostnames. Deriving host/port from the ops datasource URL works
     * only for ops_db; cross-database pg_dump/psql must map each database to
     * its own container host (overridable via OPS_DB_HOSTS when deployed
     * outside docker compose).</p>
     */
    private String[] resolveHostAndPort(String databaseName) {
        if (databaseName == null || databaseName.isBlank()) {
            return extractHostAndPort(datasourceUrl);
        }
        String mapping = System.getenv("OPS_DB_HOSTS");
        if (mapping == null) {
            mapping = System.getProperty("ops.db-hosts", "");
        }
        if (mapping != null && !mapping.isBlank()) {
            for (String entry : mapping.split(",")) {
                String[] kv = entry.split("=", 2);
                if (kv.length == 2 && kv[0].trim().equalsIgnoreCase(databaseName)) {
                    String hostPort = kv[1].trim();
                    int colon = hostPort.indexOf(":");
                    if (colon > 0) {
                        return new String[]{hostPort.substring(0, colon), hostPort.substring(colon + 1)};
                    }
                    return new String[]{hostPort, "5432"};
                }
            }
        }
        // Default docker-compose service hostnames: db-<suffix> where the
        // database name is <name>_db (e.g. auth_db -> db-auth).
        String base = databaseName.endsWith("_db")
                ? databaseName.substring(0, databaseName.length() - 3)
                : databaseName;
        String normalized = base.replace("_recommendation", "").replace("_", "-");
        String[] own = extractHostAndPort(datasourceUrl);
        return new String[]{"db-" + normalized, own[1]};
    }

    private Path ensureStorageDirectory() {
        Path dir = Paths.get(storagePath).toAbsolutePath().normalize();
        try {
            Files.createDirectories(dir);
            return dir;
        } catch (IOException e) {
            throw new BusinessRuleException("Could not create backup directory: " + e.getMessage(), e);
        }
    }

    /** Old rows may store a relative path; resolve against the storage directory. */
    private Path resolveFilePath(String storedPath) {
        Path path = Paths.get(storedPath);
        if (!path.isAbsolute()) {
            path = Paths.get(storagePath).toAbsolutePath().normalize().resolve(path);
        }
        return path.normalize();
    }

    /** Databases the ops-service is allowed to back up (ops-service superset). */
    public List<String> listAvailableDatabases() {
        List<String> databases = new ArrayList<>();
        for (String db : configuredDatabases.split(",")) {
            String trimmed = db.trim();
            if (!trimmed.isEmpty()) {
                databases.add(trimmed);
            }
        }
        return databases;
    }

    private void verifyDatabaseInList(String databaseName) {
        boolean found = listAvailableDatabases().stream().anyMatch(d -> d.equalsIgnoreCase(databaseName));
        if (!found) {
            throw new BusinessRuleException(
                    "Unknown database: " + databaseName + ". Available: " + listAvailableDatabases());
        }
    }

    // ------------------------------------------------------------------
    // Backup lifecycle
    // ------------------------------------------------------------------

    /**
     * Create a database backup. A {@code null} or blank database resolves to the
     * ops-service's own database (the monolith behavior).
     */
    public Backup createBackup(BackupType backupType, String createdBy, String description, String databaseName) {
        if (databaseName == null || databaseName.isBlank()) {
            databaseName = extractDatabaseName(datasourceUrl);
        }
        verifyDatabaseInList(databaseName);

        String[] hostPort = resolveHostAndPort(databaseName);
        String host = hostPort[0];
        String port = hostPort[1];

        String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"));
        String backupFileName = String.format("backup_%s_%s.sql", databaseName, timestamp);

        Backup backup = new Backup();
        backup.setDatabaseName(databaseName);
        backup.setBackupType(backupType);
        backup.setStatus(BackupStatus.IN_PROGRESS);
        backup.setCreatedBy(createdBy != null ? createdBy : "SYSTEM");
        backup.setDescription(description);
        backup.setBackupFileName(backupFileName);

        Path backupFilePath = ensureStorageDirectory().resolve(backupFileName);
        backup.setBackupFilePath(backupFilePath.toString());

        // Persist the IN_PROGRESS record immediately so there is always a trace,
        // even if pg_dump never starts or fails.
        backup = backupRepository.save(backup);

        try {
            List<String> command = new ArrayList<>(List.of(
                    pgBin("pg_dump"),
                    "-h", host,
                    "-p", port,
                    "-U", datasourceUsername,
                    "-d", databaseName,
                    "-f", backupFilePath.toString(),
                    "--no-password"));
            Map<String, String> environment = Map.of(
                    "PGPASSWORD", datasourcePassword != null ? datasourcePassword : "");

            log.info("Starting backup: {}", backup.getBackupFileName());
            BackupCommandResult result = commandRunner.execute(command, environment);

            if (result.timedOut()) {
                markFailed(backup, "Backup timed out after 60 minutes (pg_dump was killed)");
                throw new BusinessRuleException("Backup timed out after 60 minutes (pg_dump was killed)");
            }

            if (result.succeeded()) {
                long fileSize = Files.size(backupFilePath);
                backup.setFileSizeBytes(fileSize);
                backup.setStatus(BackupStatus.COMPLETED);
                backup = backupRepository.save(backup);
                log.info("Backup completed: {} ({} bytes)", backup.getBackupFileName(), fileSize);
                cleanupOldBackups();
                return backup;
            }

            String message = "Backup failed (pg_dump exit code " + result.exitCode() + ")";
            if (result.output() != null && !result.output().isBlank()) {
                message += ": " + result.output().trim();
            }
            markFailed(backup, message);
            log.error(message);
            throw new BusinessRuleException(message);
        } catch (BusinessRuleException e) {
            if (backup.getStatus() != BackupStatus.FAILED) {
                markFailed(backup, e.getMessage());
            }
            log.error("Backup failed: {}", e.getMessage(), e);
            throw e;
        } catch (Exception e) {
            markFailed(backup, "Failed to create backup: " + e.getMessage());
            log.error("Backup failed unexpectedly: {}", e.getMessage(), e);
            throw new BusinessRuleException("Failed to create backup: " + e.getMessage(), e);
        }
    }

    /** Persist FAILED status together with the reason so the UI can show it. */
    private void markFailed(Backup backup, String message) {
        backup.setStatus(BackupStatus.FAILED);
        String trimmed = message != null && message.length() > 2000 ? message.substring(0, 2000) : message;
        backup.setErrorMessage(trimmed);
        backupRepository.save(backup);
    }

    /**
     * Restore the target database from a backup. Not {@code @Transactional} — the
     * restore runs through psql as an external process and the record is updated
     * best-effort afterwards.
     */
    public void restoreBackup(Long backupId, String restoredBy) {
        Backup backup = getBackupById(backupId);
        if (backup.getStatus() == BackupStatus.FAILED) {
            throw new BusinessRuleException("Cannot restore from a failed backup");
        }

        String[] hostPort = resolveHostAndPort(backup.getDatabaseName());
        String host = hostPort[0];
        String port = hostPort[1];

        Path backupFilePath = resolveFilePath(backup.getBackupFilePath());
        if (!Files.exists(backupFilePath)) {
            throw new ResourceNotFoundException("Backup file not found: " + backupFilePath);
        }

        try {
            List<String> command = new ArrayList<>(List.of(
                    pgBin("psql"),
                    "-h", host,
                    "-p", port,
                    "-U", datasourceUsername,
                    "-d", backup.getDatabaseName(),
                    "-f", backupFilePath.toString(),
                    "--no-password"));
            Map<String, String> environment = Map.of(
                    "PGPASSWORD", datasourcePassword != null ? datasourcePassword : "");

            log.info("Starting restore from backup: {}", backup.getBackupFileName());
            BackupCommandResult result = commandRunner.execute(command, environment);

            if (result.timedOut()) {
                throw new BusinessRuleException("Restore timed out after 60 minutes (psql was killed)");
            }

            if (!result.succeeded()) {
                String message = "Restore failed (psql exit code " + result.exitCode() + ")";
                if (result.output() != null && !result.output().isBlank()) {
                    message += ": " + result.output().trim();
                }
                log.error(message);
                throw new BusinessRuleException(message);
            }

            log.info("Restore completed from backup: {}", backup.getBackupFileName());
            // The restore may have overwritten the backup table itself, so treat a
            // failed status update as non-fatal (monolith behavior).
            try {
                backup.setStatus(BackupStatus.RESTORED);
                backup.setRestoredAt(LocalDateTime.now());
                backup.setRestoredBy(restoredBy);
                backupRepository.save(backup);
            } catch (Exception saveEx) {
                log.warn("Could not update backup status after restore (backup table may have been overwritten): {}",
                        saveEx.getMessage());
            }
        } catch (BusinessRuleException e) {
            log.error("Restore failed: {}", e.getMessage(), e);
            throw e;
        } catch (Exception e) {
            log.error("Restore failed unexpectedly: {}", e.getMessage(), e);
            throw new BusinessRuleException("Failed to restore backup: " + e.getMessage(), e);
        }
    }

    @Transactional(readOnly = true)
    public List<Backup> getAllBackups() {
        return backupRepository.findAllByOrderByCreatedAtDesc();
    }

    @Transactional(readOnly = true)
    public Backup getBackupById(Long id) {
        return backupRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Backup not found with id: " + id));
    }

    public InputStream getBackupFileStream(Long backupId) throws IOException {
        Backup backup = getBackupById(backupId);
        Path file = resolveFilePath(backup.getBackupFilePath());
        if (!Files.exists(file)) {
            throw new ResourceNotFoundException("Backup file not found: " + file);
        }
        return Files.newInputStream(file);
    }

    @Transactional
    public void deleteBackup(Long id) {
        Backup backup = getBackupById(id);
        try {
            Path file = resolveFilePath(backup.getBackupFilePath());
            if (Files.exists(file)) {
                Files.delete(file);
                log.info("Deleted backup file: {}", file);
            }
        } catch (IOException e) {
            log.error("Error deleting backup file: {}", e.getMessage(), e);
        }
        backupRepository.delete(backup);
        log.info("Deleted backup record: {}", id);
    }

    // ------------------------------------------------------------------
    // Scheduling & retention
    // ------------------------------------------------------------------

    /** Daily automated backup (monolith cron {@code backup.schedule.cron}). */
    @Scheduled(cron = "${backup.schedule.cron:0 0 2 * * ?}")
    public void scheduledBackup() {
        log.info("Starting scheduled backup...");
        try {
            createBackup(BackupType.SCHEDULED, "SYSTEM", "Automated daily backup", null);
        } catch (Exception e) {
            log.error("Scheduled backup failed: {}", e.getMessage(), e);
        }
    }

    /**
     * Standalone retention sweep — runs even when no backup succeeds.
     * Previously cleanup only ran after a successful create, so FAILED rows
     * accumulated forever whenever pg_dump was broken.
     */
    @Scheduled(cron = "${backup.retention.cron:0 30 2 * * ?}")
    public void scheduledRetentionCleanup() {
        log.info("Starting scheduled retention cleanup (older than {} days)...", retentionDays);
        cleanupOldBackups();
    }

    /**
     * Remove backups older than {@code backup.retention.days}; restored ones
     * are kept. FAILED rows are kept for {@code backup.retention.failed-days}
     * (default 7) so admins can still diagnose recent failures from the UI.
     */
    private void cleanupOldBackups() {
        try {
            LocalDateTime now = LocalDateTime.now();
            LocalDateTime generalCutoff = now.minusDays(retentionDays);
            LocalDateTime failedCutoff = now.minusDays(Math.max(1, failedRetentionDays));
            List<Backup> oldBackups = backupRepository.findAllByOrderByCreatedAtDesc().stream()
                    .filter(b -> b.getCreatedAt() != null)
                    .filter(b -> b.getStatus() != BackupStatus.RESTORED)
                    .filter(b -> b.getStatus() == BackupStatus.FAILED
                            ? b.getCreatedAt().isBefore(failedCutoff)
                            : b.getCreatedAt().isBefore(generalCutoff))
                    .toList();

            for (Backup backup : oldBackups) {
                deleteBackup(backup.getId());
            }

            if (!oldBackups.isEmpty()) {
                log.info("Cleaned up {} old backup(s)", oldBackups.size());
            }
        } catch (Exception e) {
            log.error("Error cleaning up old backups: {}", e.getMessage(), e);
        }
    }
}