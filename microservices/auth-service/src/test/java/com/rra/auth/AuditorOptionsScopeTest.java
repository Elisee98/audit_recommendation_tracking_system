package com.rra.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import com.rra.auth.audit.AuditLogger;
import com.rra.auth.client.NotificationClient;
import com.rra.auth.dto.AuditorOptionResponse;
import com.rra.auth.model.User;
import com.rra.auth.repository.SignupRequestRepository;
import com.rra.auth.repository.UserRepository;
import com.rra.auth.service.CurrentUserContext;
import com.rra.auth.service.EmailService;
import com.rra.auth.service.UserManagementService;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

class AuditorOptionsScopeTest {

    private final UserRepository userRepository = mock(UserRepository.class);
    private final UserManagementService service = new UserManagementService(
            userRepository,
            mock(SignupRequestRepository.class),
            mock(PasswordEncoder.class),
            mock(EmailService.class),
            mock(NotificationClient.class),
            mock(CurrentUserContext.class),
            mock(AuditLogger.class));

    @Test
    void internalAuditRequesterGetsOnlyInternalAuditors() {
        User requester = userWithRole(User.Role.INTERNAL_AUDITOR);
        when(userRepository.findActiveByRoles(List.of(User.Role.INTERNAL_AUDITOR)))
                .thenReturn(List.of(userWithRole(User.Role.INTERNAL_AUDITOR)));

        List<AuditorOptionResponse> options = service.getAuditorOptions(requester);

        assertThat(options).extracting(AuditorOptionResponse::getRole).containsExactly("INTERNAL_AUDITOR");
        verify(userRepository).findActiveByRoles(List.of(User.Role.INTERNAL_AUDITOR));
    }

    @Test
    void qmsRequesterGetsOnlyQmsAuditors() {
        User requester = userWithRole(User.Role.QMS_AUDITOR);
        when(userRepository.findActiveByRoles(List.of(User.Role.QMS_AUDITOR)))
                .thenReturn(List.of(userWithRole(User.Role.QMS_AUDITOR)));

        List<AuditorOptionResponse> options = service.getAuditorOptions(requester);

        assertThat(options).extracting(AuditorOptionResponse::getRole).containsExactly("QMS_AUDITOR");
        verify(userRepository).findActiveByRoles(List.of(User.Role.QMS_AUDITOR));
    }

    private static User userWithRole(User.Role role) {
        User user = new User();
        user.setId(1L);
        user.setRole(role);
        user.setUserId("123456");
        user.setEmail("auditor@example.test");
        return user;
    }
}
