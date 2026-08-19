package rra.gov.rw.audit.dto;

import rra.gov.rw.audit.model.Backup;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class BackupRequest {
    private String backupType; // FULL, MANUAL
    private String description;
}

