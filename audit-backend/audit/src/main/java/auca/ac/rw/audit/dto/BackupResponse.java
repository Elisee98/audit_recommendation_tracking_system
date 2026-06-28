package auca.ac.rw.audit.dto;

import auca.ac.rw.audit.model.Backup;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BackupResponse {
    private Long id;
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
}

