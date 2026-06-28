package auca.ac.rw.audit.controller;

import auca.ac.rw.audit.dto.BackupRequest;
import auca.ac.rw.audit.dto.BackupResponse;
import auca.ac.rw.audit.model.Backup;
import auca.ac.rw.audit.model.User;
import auca.ac.rw.audit.repository.UserRepository;
import auca.ac.rw.audit.util.PermissionUtil;
import auca.ac.rw.audit.service.BackupService;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.io.InputStream;
import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/backups")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class BackupController {
    private final BackupService backupService;
    private final UserRepository userRepository;

    /**
     * Format file size in human-readable format
     */
    private String formatFileSize(long bytes) {
        if (bytes < 1024) return bytes + " B";
        if (bytes < 1024 * 1024) return String.format("%.2f KB", bytes / 1024.0);
        if (bytes < 1024 * 1024 * 1024) return String.format("%.2f MB", bytes / (1024.0 * 1024.0));
        return String.format("%.2f GB", bytes / (1024.0 * 1024.0 * 1024.0));
    }

    /**
     * Convert Backup entity to BackupResponse DTO
     */
    private BackupResponse mapToResponse(Backup backup) {
        return BackupResponse.builder()
                .id(backup.getId())
                .backupFileName(backup.getBackupFileName())
                .backupFilePath(backup.getBackupFilePath())
                .fileSizeBytes(backup.getFileSizeBytes())
                .fileSizeFormatted(backup.getFileSizeBytes() != null ? formatFileSize(backup.getFileSizeBytes()) : "N/A")
                .backupType(backup.getBackupType() != null ? backup.getBackupType().name() : null)
                .status(backup.getStatus() != null ? backup.getStatus().name() : null)
                .createdAt(backup.getCreatedAt())
                .createdBy(backup.getCreatedBy())
                .description(backup.getDescription())
                .restoredAt(backup.getRestoredAt())
                .restoredBy(backup.getRestoredBy())
                .build();
    }

    /**
     * Create a manual backup
     */
    @PostMapping
    public ResponseEntity<?> createBackup(
            @RequestBody BackupRequest request,
            @RequestHeader(value = "X-User-Email", required = false) String userEmail) {
        try {
            User user = userRepository.findByEmail(userEmail)
                    .orElseThrow(() -> new RuntimeException("User not found"));
            
            if (!PermissionUtil.canManageUsersAndBackups(user)) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN)
                        .body(new ErrorResponse("Only the Internal Audit Director can create backups"));
            }

            Backup.BackupType backupType = Backup.BackupType.MANUAL;
            if (request.getBackupType() != null) {
                try {
                    backupType = Backup.BackupType.valueOf(request.getBackupType().toUpperCase());
                } catch (IllegalArgumentException e) {
                    backupType = Backup.BackupType.MANUAL;
                }
            }

            Backup backup = backupService.createBackup(
                    backupType,
                    userEmail,
                    request.getDescription()
            );

            return ResponseEntity.status(HttpStatus.CREATED).body(mapToResponse(backup));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(new ErrorResponse(e.getMessage()));
        }
    }

    /**
     * Get all backups
     */
    @GetMapping
    public ResponseEntity<?> getAllBackups(
            @RequestHeader(value = "X-User-Email", required = false) String userEmail) {
        try {
            // Validate user permissions
            User user = userRepository.findByEmail(userEmail)
                    .orElseThrow(() -> new RuntimeException("User not found"));
            
            if (!PermissionUtil.canManageUsersAndBackups(user)) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN)
                        .body(new ErrorResponse("Only the Internal Audit Director can view backups"));
            }

            List<BackupResponse> backups = backupService.getAllBackups().stream()
                    .map(this::mapToResponse)
                    .collect(Collectors.toList());

            return ResponseEntity.ok(backups);
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(new ErrorResponse(e.getMessage()));
        }
    }

    /**
     * Get backup by ID
     */
    @GetMapping("/{id}")
    public ResponseEntity<?> getBackupById(
            @PathVariable Long id,
            @RequestHeader(value = "X-User-Email", required = false) String userEmail) {
        try {
            // Validate user permissions
            User user = userRepository.findByEmail(userEmail)
                    .orElseThrow(() -> new RuntimeException("User not found"));
            
            if (!PermissionUtil.canManageUsersAndBackups(user)) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN)
                        .body(new ErrorResponse("Only the Internal Audit Director can view backups"));
            }

            Backup backup = backupService.getBackupById(id);
            return ResponseEntity.ok(mapToResponse(backup));
        } catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(new ErrorResponse(e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(new ErrorResponse(e.getMessage()));
        }
    }

    /**
     * Download backup file
     */
    @GetMapping("/{id}/download")
    public ResponseEntity<?> downloadBackup(
            @PathVariable Long id,
            @RequestHeader(value = "X-User-Email", required = false) String userEmail) {
        try {
            // Validate user permissions
            User user = userRepository.findByEmail(userEmail)
                    .orElseThrow(() -> new RuntimeException("User not found"));
            
            if (!PermissionUtil.canManageUsersAndBackups(user)) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN)
                        .body(new ErrorResponse("Only the Internal Audit Director can download backups"));
            }

            Backup backup = backupService.getBackupById(id);
            InputStream inputStream = backupService.getBackupFileStream(id);

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_OCTET_STREAM);
            headers.setContentDispositionFormData("attachment", backup.getBackupFileName());

            return ResponseEntity.ok()
                    .headers(headers)
                    .body(new InputStreamResource(inputStream));
        } catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(new ErrorResponse(e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(new ErrorResponse(e.getMessage()));
        }
    }

    /**
     * Restore database from backup
     */
    @PostMapping("/{id}/restore")
    public ResponseEntity<?> restoreBackup(
            @PathVariable Long id,
            @RequestHeader(value = "X-User-Email", required = false) String userEmail) {
        try {
            // Validate user permissions
            User user = userRepository.findByEmail(userEmail)
                    .orElseThrow(() -> new RuntimeException("User not found"));
            
            if (!PermissionUtil.canManageUsersAndBackups(user)) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN)
                        .body(new ErrorResponse("Only the Internal Audit Director can restore backups"));
            }

            backupService.restoreBackup(id, userEmail);
            return ResponseEntity.ok(new SuccessResponse("Backup restored successfully"));
        } catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(new ErrorResponse(e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(new ErrorResponse(e.getMessage()));
        }
    }

    /**
     * Delete backup
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<?> deleteBackup(
            @PathVariable Long id,
            @RequestHeader(value = "X-User-Email", required = false) String userEmail) {
        try {
            // Validate user permissions
            User user = userRepository.findByEmail(userEmail)
                    .orElseThrow(() -> new RuntimeException("User not found"));
            
            if (!PermissionUtil.canManageUsersAndBackups(user)) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN)
                        .body(new ErrorResponse("Only the Internal Audit Director can delete backups"));
            }

            backupService.deleteBackup(id);
            return ResponseEntity.ok(new SuccessResponse("Backup deleted successfully"));
        } catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(new ErrorResponse(e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(new ErrorResponse(e.getMessage()));
        }
    }

    private static class ErrorResponse {
        private String message;

        public ErrorResponse(String message) {
            this.message = message;
        }

        public String getMessage() {
            return message;
        }
    }

    private static class SuccessResponse {
        private String message;

        public SuccessResponse(String message) {
            this.message = message;
        }

        public String getMessage() {
            return message;
        }
    }
}

