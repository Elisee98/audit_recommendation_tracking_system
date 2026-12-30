package com.rra.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import com.rra.auth.audit.AuditLogger;
import com.rra.auth.client.NotificationClient;
import com.rra.auth.model.User;
import com.rra.auth.repository.SignupRequestRepository;
import com.rra.auth.repository.UserRepository;
import com.rra.auth.service.CurrentUserContext;
import com.rra.auth.service.EmailService;
import com.rra.auth.service.UserManagementService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * Admin password-reset contract: the reset result must reflect whether the
 * temporary-password email was actually delivered, so administrators get an
 * accurate warning instead of a false success when mail delivery fails.
 */
class UserManagementServiceResetPasswordTest {

    private UserRepository userRepository;
    private EmailService emailService;
    private AuditLogger auditLogger;
    private UserManagementService service;
    private User admin;
    private User target;

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        emailService = mock(EmailService.class);
        auditLogger = mock(AuditLogger.class);
        PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
        when(passwordEncoder.encode(anyString())).thenReturn("encoded-hash");
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        admin = new User();
        admin.setId(1L);
        admin.setEmail("admin@rra.gov.rw");
        admin.setRole(User.Role.ADMIN);

        target = new User();
        target.setId(5L);
        target.setEmail("staff@rra.gov.rw");
        target.setRole(User.Role.DEPARTMENTAL_STAFF);
        when(userRepository.findById(5L)).thenReturn(Optional.of(target));

        service = new UserManagementService(userRepository, mock(SignupRequestRepository.class),
                passwordEncoder, emailService, mock(NotificationClient.class),
                mock(CurrentUserContext.class), auditLogger);
    }

    @Test
    void returnsTrueWhenTempPasswordEmailIsSent() {
        boolean emailSent = service.resetPassword(5L, "forgot password", admin);

        assertThat(emailSent).isTrue();
        verify(emailService).sendTempPasswordEmail(eq("staff@rra.gov.rw"), anyString());
        verify(userRepository).save(target);
        verify(auditLogger).record(eq(admin), eq("PASSWORD_RESET"), eq("USER"), eq("5"),
                eq(AuditLogger.OUTCOME_SUCCESS), contains("temporary password emailed"));
    }

    @Test
    void returnsFalseAndStillResetsPasswordWhenEmailFails() {
        doThrow(new RuntimeException("SMTP down")).when(emailService)
                .sendTempPasswordEmail(anyString(), anyString());

        boolean emailSent = service.resetPassword(5L, "forgot password", admin);

        assertThat(emailSent).isFalse();
        // The password itself was still reset and flagged temporary.
        verify(userRepository).save(target);
        assertThat(target.getIsTempPassword()).isTrue();
        verify(auditLogger).record(eq(admin), eq("PASSWORD_RESET"), eq("USER"), eq("5"),
                eq(AuditLogger.OUTCOME_SUCCESS), contains("email FAILED"));
    }

    @Test
    void nonManagerCannotResetPasswords() {
        User staff = new User();
        staff.setId(9L);
        staff.setRole(User.Role.DEPARTMENTAL_STAFF);

        assertThatThrownBy(() -> service.resetPassword(5L, null, staff))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Only authorized user managers");
        verify(emailService, never()).sendTempPasswordEmail(any(), any());
    }
}
