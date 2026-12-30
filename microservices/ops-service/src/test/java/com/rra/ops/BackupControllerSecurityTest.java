package com.rra.ops;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

import com.rra.ops.controller.BackupController;
import com.rra.ops.logging.GlobalExceptionHandler;
import com.rra.ops.model.Backup;
import com.rra.ops.model.Backup.BackupStatus;
import com.rra.ops.model.Backup.BackupType;
import com.rra.common.security.CurrentUserArgumentResolver;
import com.rra.ops.security.OpsAccessPolicy;
import com.rra.ops.service.BackupService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/**
 * Proves the ADMIN-only rule end-to-end through the real access policy and
 * exception handler: every /api/backups endpoint returns 403 for a non-ADMIN
 * principle and passes for an ADMIN one.
 */
class BackupControllerSecurityTest {

    private MockMvc mockMvc;
    private BackupService backupService;

    @BeforeEach
    void setUp() {
        backupService = mock(BackupService.class);
        BackupController controller = new BackupController(backupService, new OpsAccessPolicy());
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .setCustomArgumentResolvers(new CurrentUserArgumentResolver())
                .build();
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    private static void authenticate(String role) {
        GrantedAuthority authority = new SimpleGrantedAuthority("ROLE_" + role);
        UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
                "user@rra.gov.rw", null, Collections.singleton(authority));
        SecurityContextHolder.getContext().setAuthentication(auth);
    }

    @Test
    void departmentStaffCannotListBackups() throws Exception {
        authenticate("DEPARTMENTAL_STAFF");
        mockMvc.perform(get("/api/backups"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Only ADMIN can manage backups"));
    }

    @Test
    void departmentStaffCannotDownloadBackup() throws Exception {
        authenticate("DEPARTMENTAL_STAFF");
        mockMvc.perform(get("/api/backups/1/download"))
                .andExpect(status().isForbidden());
    }

    @Test
    void departmentStaffCannotDeleteBackup() throws Exception {
        authenticate("DEPARTMENTAL_STAFF");
        mockMvc.perform(delete("/api/backups/1"))
                .andExpect(status().isForbidden());
    }

    @Test
    void departmentStaffCannotRestoreBackup() throws Exception {
        authenticate("DEPARTMENTAL_STAFF");
        mockMvc.perform(post("/api/backups/1/restore"))
                .andExpect(status().isForbidden());
    }

    @Test
    void departmentStaffCannotCreateBackup() throws Exception {
        authenticate("DEPARTMENTAL_STAFF");
        mockMvc.perform(post("/api/backups")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"backupType\":\"MANUAL\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void auditorCannotDownloadBackup() throws Exception {
        authenticate("INTERNAL_AUDITOR");
        mockMvc.perform(get("/api/backups/1/download"))
                .andExpect(status().isForbidden());
    }

    @Test
    void noPrincipalCannotModifyBackups() throws Exception {
        mockMvc.perform(delete("/api/backups/1"))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminCanListBackups() throws Exception {
        authenticate("ADMIN");
        when(backupService.getAllBackups()).thenReturn(List.of());
        mockMvc.perform(get("/api/backups").header("X-User-Email", "admin@rra.gov.rw"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());
    }

    @Test
    void adminCanCreateBackup() throws Exception {
        authenticate("ADMIN");
        Backup backup = new Backup();
        backup.setId(1L);
        backup.setDatabaseName("ops_db");
        backup.setBackupFileName("backup_ops_db.sql");
        backup.setBackupFilePath("uploads/backups/backup_ops_db.sql");
        backup.setBackupType(BackupType.MANUAL);
        backup.setStatus(BackupStatus.COMPLETED);
        backup.setCreatedAt(LocalDateTime.now());
        backup.setCreatedBy("admin@rra.gov.rw");
        when(backupService.createBackup(any(BackupType.class), anyString(), any(), any()))
                .thenReturn(backup);

        mockMvc.perform(post("/api/backups")
                        .header("X-User-Email", "admin@rra.gov.rw")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"backupType\":\"MANUAL\",\"description\":\"x\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.backupFileName").value("backup_ops_db.sql"))
                .andExpect(jsonPath("$.status").value("COMPLETED"));
    }

    @Test
    void adminCanDownloadBackup() throws Exception {
        authenticate("ADMIN");
        Backup backup = new Backup();
        backup.setId(1L);
        backup.setBackupFileName("backup_ops_db.sql");
        when(backupService.getBackupById(1L)).thenReturn(backup);
        when(backupService.getBackupFileStream(1L)).thenReturn(
                new java.io.ByteArrayInputStream(new byte[]{1, 2, 3}));

        mockMvc.perform(get("/api/backups/1/download").header("X-User-Email", "admin@rra.gov.rw"))
                .andExpect(status().isOk())
                .andExpect(result -> assertTrue(result.getResponse().getHeader("Content-Disposition")
                        .contains("backup_ops_db.sql")));
    }

    @Test
    void adminCanRestoreBackup() throws Exception {
        authenticate("ADMIN");
        mockMvc.perform(post("/api/backups/1/restore").header("X-User-Email", "admin@rra.gov.rw"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Backup restored successfully"));
    }

    @Test
    void adminCanDeleteBackup() throws Exception {
        authenticate("ADMIN");
        mockMvc.perform(delete("/api/backups/1").header("X-User-Email", "admin@rra.gov.rw"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Backup deleted successfully"));
    }

    @Test
    void legacyBackupPrefixAliasRequiresAdmin() throws Exception {
        authenticate("DEPARTMENTAL_STAFF");
        mockMvc.perform(get("/api/backup/1"))
                .andExpect(status().isForbidden());
    }
}