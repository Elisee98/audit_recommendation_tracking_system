package com.rra.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import com.rra.auth.audit.AuditLogger;
import com.rra.auth.dto.UserResponse;
import com.rra.auth.model.User;
import com.rra.auth.repository.SignupRequestRepository;
import com.rra.auth.repository.UserRepository;
import com.rra.auth.service.CurrentUserContext;
import com.rra.auth.service.EmailService;
import com.rra.auth.client.NotificationClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * Signup-approval delegation contract: the Director IA and Team Leader QMS
 * (user-managers) may grant and revoke backup signup-approval rights to
 * eligible auditors on their own track, subject to a per-track cap of two.
 */
class UserManagementServiceSignupApprovalDelegationTest {

    private UserRepository userRepository;
    private PasswordEncoder passwordEncoder;
    private AuditLogger auditLogger;
    private UserManagementService service;
    private User director;
    private User internalAuditor;
    private User secondInternalAuditor;
    private User qmsAuditor;
    private User staff;
    private User thirdInternalAuditor;

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        passwordEncoder = mock(PasswordEncoder.class);
        auditLogger = mock(AuditLogger.class);

        when(passwordEncoder.encode(anyString())).thenReturn("encoded-hash");
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        director = new User();
        director.setId(1L);
        director.setEmail("director@rra.gov.rw");
        director.setRole(User.Role.DIRECTOR_IA);

        internalAuditor = new User();
        internalAuditor.setId(2L);
        internalAuditor.setEmail("ia@rra.gov.rw");
        internalAuditor.setRole(User.Role.INTERNAL_AUDITOR);

        secondInternalAuditor = new User();
        secondInternalAuditor.setId(3L);
        secondInternalAuditor.setEmail("ia2@rra.gov.rw");
        secondInternalAuditor.setRole(User.Role.INTERNAL_AUDITOR);

        qmsAuditor = new User();
        qmsAuditor.setId(4L);
        qmsAuditor.setEmail("qms@rra.gov.rw");
        qmsAuditor.setRole(User.Role.QMS_AUDITOR);

        staff = new User();
        staff.setId(5L);
        staff.setEmail("staff@rra.gov.rw");
        staff.setRole(User.Role.DEPARTMENTAL_STAFF);

        thirdInternalAuditor = new User();
        thirdInternalAuditor.setId(6L);
        thirdInternalAuditor.setEmail("ia3@rra.gov.rw");
        thirdInternalAuditor.setRole(User.Role.INTERNAL_AUDITOR);

        when(userRepository.findById(2L)).thenReturn(Optional.of(internalAuditor));
        when(userRepository.findById(3L)).thenReturn(Optional.of(secondInternalAuditor));
        when(userRepository.findById(4L)).thenReturn(Optional.of(qmsAuditor));
        when(userRepository.findById(5L)).thenReturn(Optional.of(staff));
        when(userRepository.findById(6L)).thenReturn(Optional.of(thirdInternalAuditor));

        when(userRepository.findByRoleAndSignupApprovalDelegatedTrue(any(User.Role.class)))
                .thenAnswer(inv -> {
                    if (inv.getArgument(0) == User.Role.INTERNAL_AUDITOR) {
                        java.util.ArrayList<User> delegated = new java.util.ArrayList<>();
                        if (Boolean.TRUE.equals(internalAuditor.getSignupApprovalDelegated())) {
                            delegated.add(internalAuditor);
                        }
                        if (Boolean.TRUE.equals(secondInternalAuditor.getSignupApprovalDelegated())) {
                            delegated.add(secondInternalAuditor);
                        }
                        if (Boolean.TRUE.equals(thirdInternalAuditor.getSignupApprovalDelegated())) {
                            delegated.add(thirdInternalAuditor);
                        }
                        return delegated;
                    }
                    return List.of();
                });
        service = new UserManagementService(userRepository, mock(SignupRequestRepository.class),
                passwordEncoder, mock(EmailService.class), mock(NotificationClient.class),
                mock(CurrentUserContext.class), auditLogger);

    }
    @Test
    void directorCanDelegateSignupApprovalToInternalAuditor() {
        UserResponse response = service.delegateSignupApproval(internalAuditor.getId(), director);

        assertThat(response.getRole()).isEqualTo("INTERNAL_AUDITOR");
        assertThat(internalAuditor.getSignupApprovalDelegated()).isTrue();
        verify(auditLogger).recordChange(eq(director), eq("SIGNUP_APPROVAL_DELEGATED"), eq("USER"), eq("2"),
                eq("signupApprovalDelegated"), eq("false"), eq("true"), contains("backup approver for the AUDIT track"));
    }

    @Test
    void directorCannotDelegateToDifferentTrack() {
        assertThatThrownBy(() -> service.delegateSignupApproval(qmsAuditor.getId(), director))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Track mismatch");
    }

    @Test
    void directorCannotDelegateNonAuditor() {
        assertThatThrownBy(() -> service.delegateSignupApproval(staff.getId(), director))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("can only be granted to INTERNAL_AUDITOR");
    }

    @Test
    void maximumTwoDelegatedApproversPerTrackEnforced() {
        service.delegateSignupApproval(internalAuditor.getId(), director);
        service.delegateSignupApproval(secondInternalAuditor.getId(), director);

        assertThatThrownBy(() -> service.delegateSignupApproval(thirdInternalAuditor.getId(), director))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Maximum of 2 delegated signup approvers");
    }

    @Test
    void directorCanRevokeDelegation() {
        service.delegateSignupApproval(internalAuditor.getId(), director);

        UserResponse response = service.removeSignupApprovalDelegation(internalAuditor.getId(), director);

        assertThat(response.getRole()).isEqualTo("INTERNAL_AUDITOR");
        assertThat(internalAuditor.getSignupApprovalDelegated()).isFalse();
        verify(auditLogger).recordChange(eq(director), eq("SIGNUP_APPROVAL_DELEGATION_REMOVED"), eq("USER"), eq("2"),
                eq("signupApprovalDelegated"), eq("true"), eq("false"), contains("Removed signup approval delegation"));
    }

    @Test
    void nonManagerCannotDelegateSignupApproval() {
        assertThatThrownBy(() -> service.delegateSignupApproval(internalAuditor.getId(), staff))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Access denied: only administrators, Director IA, and Team Leader QMS")
                .hasMessageContaining("assign signup approval delegation");
        verify(userRepository, never()).save(any(User.class));
    }
}
