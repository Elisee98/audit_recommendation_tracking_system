package rra.gov.rw.audit.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "backups")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Backup {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "backup_file_name", nullable = false, unique = true)
    private String backupFileName;

    @Column(name = "backup_file_path", nullable = false)
    private String backupFilePath;

    @Column(name = "file_size_bytes")
    private Long fileSizeBytes;

    @Enumerated(EnumType.STRING)
    @Column(name = "backup_type", nullable = false)
    private BackupType backupType;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private BackupStatus status;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "created_by")
    private String createdBy; // User email or "SYSTEM" for automated backups

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "restored_at")
    private LocalDateTime restoredAt;

    @Column(name = "restored_by")
    private String restoredBy;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
        if (status == null) {
            status = BackupStatus.COMPLETED;
        }
    }

    public enum BackupType {
        FULL,           // Complete database backup
        INCREMENTAL,    // Incremental backup (future enhancement)
        SCHEDULED,     // Automated scheduled backup
        MANUAL         // Manual backup triggered by admin
    }

    public enum BackupStatus {
        IN_PROGRESS,
        COMPLETED,
        FAILED,
        RESTORED
    }
}

