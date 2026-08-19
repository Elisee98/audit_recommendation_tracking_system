package rra.gov.rw.audit.service;

import rra.gov.rw.audit.exception.BusinessRuleException;
import rra.gov.rw.audit.exception.ResourceNotFoundException;
import rra.gov.rw.audit.model.Backup;
import rra.gov.rw.audit.repository.BackupRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class BackupService {
    private final BackupRepository backupRepository;

    @Value("${spring.datasource.url}")
    private String datasourceUrl;

    @Value("${spring.datasource.username}")
    private String datasourceUsername;

    @Value("${spring.datasource.password}")
    private String datasourcePassword;

    @Value("${backup.storage.path:./backups}")
    private String backupStoragePath;

    @Value("${backup.retention.days:30}")
    private int backupRetentionDays;

    @Value("${backup.pg-bin-path:}")
    private String pgBinPath;

    /**
     * Resolve the full path to a PostgreSQL binary (pg_dump / psql).
     * Uses backup.pg-bin-path if set, otherwise falls back to just the command name
     * (works when pg bin dir is on PATH, e.g. Linux/macOS).
     */
    private String pgBin(String command) {
        if (pgBinPath != null && !pgBinPath.isBlank()) {
            return Paths.get(pgBinPath.trim(), command).toString();
        }
        return command; // assume it's on PATH
    }

    /**
     * Extract database name from JDBC URL
     */
    private String extractDatabaseName(String jdbcUrl) {
        // jdbc:postgresql://localhost:5432/auditdb
        String[] parts = jdbcUrl.split("/");
        if (parts.length > 0) {
            String dbPart = parts[parts.length - 1];
            // Remove query parameters if any
            int queryIndex = dbPart.indexOf("?");
            return queryIndex > 0 ? dbPart.substring(0, queryIndex) : dbPart;
        }
        return "auditdb";
    }

    /**
     * Extract host and port from JDBC URL
     */
    private String[] extractHostAndPort(String jdbcUrl) {
        // jdbc:postgresql://localhost:5432/auditdb
        String hostPort = jdbcUrl.substring("jdbc:postgresql://".length());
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
     * Create a backup directory if it doesn't exist
     */
    private void ensureBackupDirectoryExists() throws IOException {
        Path backupDir = Paths.get(backupStoragePath);
        if (!Files.exists(backupDir)) {
            Files.createDirectories(backupDir);
            log.info("Created backup directory: {}", backupStoragePath);
        }
    }

    /**
     * Create a database backup.
     * Not @Transactional — pg_dump runs as an external process. Wrapping in a JPA
     * transaction means any exception thrown after save() causes a rollback and the
     * FAILED status record never commits. Each backupRepository.save() runs in its
     * own short transaction via Spring Data's default @Transactional on save().
     */
    public Backup createBackup(Backup.BackupType backupType, String createdBy, String description) {
        String databaseName = extractDatabaseName(datasourceUrl);
        String[] hostPort = extractHostAndPort(datasourceUrl);
        String host = hostPort[0];
        String port = hostPort[1];

        String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"));
        String backupFileName = String.format("backup_%s_%s.sql", databaseName, timestamp);

        Backup backup = new Backup();
        backup.setBackupType(backupType);
        backup.setStatus(Backup.BackupStatus.IN_PROGRESS);
        backup.setCreatedBy(createdBy != null ? createdBy : "SYSTEM");
        backup.setDescription(description);
        backup.setBackupFileName(backupFileName);

        try {
            ensureBackupDirectoryExists();
            Path backupFilePath = Paths.get(backupStoragePath, backupFileName).toAbsolutePath();
            backup.setBackupFilePath(backupFilePath.toString());
        } catch (IOException e) {
            throw new BusinessRuleException("Could not create backup directory: " + e.getMessage(), e);
        }

        // Persist the IN_PROGRESS record immediately so there is always a trace,
        // even if pg_dump never starts or fails.
        backup = backupRepository.save(backup);

        try {
            Path backupFilePath = Paths.get(backup.getBackupFilePath());

            ProcessBuilder processBuilder = new ProcessBuilder(
                    pgBin("pg_dump"),
                    "-h", host,
                    "-p", port,
                    "-U", datasourceUsername,
                    "-d", databaseName,
                    "-f", backupFilePath.toString(),
                    "--no-password"
            );
            processBuilder.environment().put("PGPASSWORD", datasourcePassword);
            processBuilder.redirectErrorStream(true);

            log.info("Starting backup: {}", backup.getBackupFileName());
            Process process = processBuilder.start();

            StringBuilder output = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    log.debug("pg_dump: {}", line);
                    output.append(line).append('\n');
                }
            }

            boolean finished = process.waitFor(60, TimeUnit.MINUTES);
            if (!finished) {
                process.destroyForcibly();
                backup.setStatus(Backup.BackupStatus.FAILED);
                backupRepository.save(backup);
                throw new BusinessRuleException("Backup timed out after 60 minutes (pg_dump was killed)");
            }

            int exitCode = process.exitValue();

            if (exitCode == 0) {
                long fileSize = Files.size(backupFilePath);
                backup.setFileSizeBytes(fileSize);
                backup.setStatus(Backup.BackupStatus.COMPLETED);
                backup = backupRepository.save(backup);
                log.info("Backup completed successfully: {} ({} bytes)", backup.getBackupFileName(), fileSize);
                cleanupOldBackups();
                return backup;
            } else {
                backup.setStatus(Backup.BackupStatus.FAILED);
                backupRepository.save(backup);
                String msg = "Backup failed (pg_dump exit code " + exitCode + ")";
                if (output.length() > 0) msg += ": " + output.toString().trim();
                log.error(msg);
                throw new BusinessRuleException(msg);
            }
        } catch (BusinessRuleException e) {
            // Mark as failed if not already saved as failed
            if (backup.getStatus() != Backup.BackupStatus.FAILED) {
                backup.setStatus(Backup.BackupStatus.FAILED);
                backupRepository.save(backup);
            }
            log.error("Error creating backup: {}", e.getMessage(), e);
            throw e;
        } catch (Exception e) {
            backup.setStatus(Backup.BackupStatus.FAILED);
            backupRepository.save(backup);
            log.error("Error creating backup: {}", e.getMessage(), e);
            throw new BusinessRuleException("Failed to create backup: " + e.getMessage(), e);
        }
    }

    /**
     * Restore database from backup.
     * Must NOT be @Transactional — the restore is performed by an external psql process,
     * not through the JPA connection. An open JPA transaction would cause Spring to attempt
     * a JDBC rollback after psql finishes, which fails with "Unable to rollback against
     * JDBC Connection" because the connection state is inconsistent.
     */
    public void restoreBackup(Long backupId, String restoredBy) {
        Backup backup = backupRepository.findById(backupId)
                .orElseThrow(() -> new ResourceNotFoundException("Backup not found with id: " + backupId));
        if (backup.getStatus() == Backup.BackupStatus.FAILED) {
            throw new BusinessRuleException("Cannot restore from a failed backup");
        }

        String databaseName = extractDatabaseName(datasourceUrl);
        String[] hostPort = extractHostAndPort(datasourceUrl);
        String host = hostPort[0];
        String port = hostPort[1];

        Path backupFilePath = Paths.get(backup.getBackupFilePath());
        
        if (!Files.exists(backupFilePath)) {
            throw new ResourceNotFoundException("Backup file not found: " + backupFilePath);
        }

        try {
            ProcessBuilder processBuilder = new ProcessBuilder(
                    pgBin("psql"),
                    "-h", host,
                    "-p", port,
                    "-U", datasourceUsername,
                    "-d", databaseName,
                    "-f", backupFilePath.toString(),
                    "--no-password"
            );
            processBuilder.environment().put("PGPASSWORD", datasourcePassword);
            processBuilder.redirectErrorStream(true);

            log.info("Starting restore from backup: {}", backup.getBackupFileName());
            Process process = processBuilder.start();

            StringBuilder output = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    log.debug("psql: {}", line);
                    output.append(line).append('\n');
                }
            }

            boolean finished = process.waitFor(60, TimeUnit.MINUTES);
            if (!finished) {
                process.destroyForcibly();
                throw new BusinessRuleException("Restore timed out after 60 minutes (psql was killed)");
            }

            int exitCode = process.exitValue();

            if (exitCode == 0) {
                log.info("Restore completed successfully from backup: {}", backup.getBackupFileName());
                // The restore may have overwritten the backup table itself, so this save
                // might see a stale or missing record — treat failure as non-fatal.
                try {
                    backup.setStatus(Backup.BackupStatus.RESTORED);
                    backup.setRestoredAt(LocalDateTime.now());
                    backup.setRestoredBy(restoredBy);
                    backupRepository.save(backup);
                } catch (Exception saveEx) {
                    log.warn("Could not update backup status after restore (backup table may have been overwritten): {}", saveEx.getMessage());
                }
            } else {
                String msg = "Restore failed (psql exit code " + exitCode + ")";
                if (output.length() > 0) msg += ": " + output.toString().trim();
                log.error(msg);
                throw new BusinessRuleException(msg);
            }
        } catch (BusinessRuleException e) {
            log.error("Error restoring backup: {}", e.getMessage(), e);
            throw e;
        } catch (Exception e) {
            log.error("Error restoring backup: {}", e.getMessage(), e);
            throw new BusinessRuleException("Failed to restore backup: " + e.getMessage(), e);
        }
    }

    /**
     * Get all backups
     */
    @Transactional(readOnly = true)
    public List<Backup> getAllBackups() {
        return backupRepository.findAllByOrderByCreatedAtDesc();
    }

    /**
     * Get backup by ID
     */
    @Transactional(readOnly = true)
    public Backup getBackupById(Long id) {
        return backupRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Backup not found with id: " + id));
    }

    /**
     * Delete backup
     */
    @Transactional
    public void deleteBackup(Long id) {
        Backup backup = backupRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Backup not found with id: " + id));

        // Delete file
        try {
            Path backupFilePath = Paths.get(backup.getBackupFilePath());
            if (Files.exists(backupFilePath)) {
                Files.delete(backupFilePath);
                log.info("Deleted backup file: {}", backupFilePath);
            }
        } catch (IOException e) {
            log.error("Error deleting backup file: {}", e.getMessage(), e);
        }

        // Delete database record
        backupRepository.delete(backup);
        log.info("Deleted backup record: {}", id);
    }

    /**
     * Scheduled daily backup at 2 AM
     */
    @Scheduled(cron = "${backup.schedule.cron:0 0 2 * * ?}")
    public void scheduledBackup() {
        log.info("Starting scheduled backup...");
        try {
            createBackup(Backup.BackupType.SCHEDULED, "SYSTEM", "Automated daily backup");
        } catch (Exception e) {
            log.error("Scheduled backup failed: {}", e.getMessage(), e);
        }
    }

    /**
     * Clean up old backups based on retention policy
     */
    private void cleanupOldBackups() {
        try {
            LocalDateTime cutoffDate = LocalDateTime.now().minusDays(backupRetentionDays);
            List<Backup> oldBackups = backupRepository.findAllByOrderByCreatedAtDesc().stream()
                    .filter(b -> b.getCreatedAt().isBefore(cutoffDate))
                    .filter(b -> b.getStatus() != Backup.BackupStatus.RESTORED) // Keep restored backups
                    .collect(Collectors.toList());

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

    /**
     * Get backup file as InputStream for download
     */
    public InputStream getBackupFileStream(Long backupId) throws IOException {
        Backup backup = getBackupById(backupId);
        Path backupFilePath = Paths.get(backup.getBackupFilePath());
        
        if (!Files.exists(backupFilePath)) {
            throw new ResourceNotFoundException("Backup file not found: " + backupFilePath);
        }
        
        return Files.newInputStream(backupFilePath);
    }
}

