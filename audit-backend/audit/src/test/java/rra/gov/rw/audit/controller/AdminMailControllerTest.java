package rra.gov.rw.audit.controller;

import rra.gov.rw.audit.dto.ApiError;
import rra.gov.rw.audit.dto.MailSelfTestResponse;
import rra.gov.rw.audit.model.Role;
import rra.gov.rw.audit.model.User;
import rra.gov.rw.audit.repository.UserRepository;
import rra.gov.rw.audit.service.AdminMailDiagnosticsService;
import rra.gov.rw.audit.service.EmailService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminMailControllerTest {

    @Mock private UserRepository userRepository;
    @Mock private EmailService emailService;

    private AdminMailController controller;

    @BeforeEach
    void setUp() {
        controller = new AdminMailController(
                new AdminMailDiagnosticsService(userRepository, emailService));
    }

    private User user(Role role, String email) {
        User u = new User();
        u.setEmail(email);
        u.setRole(role);
        return u;
    }

    private MailSelfTestResponse body(ResponseEntity<?> response) {
        return (MailSelfTestResponse) response.getBody();
    }

    @Test
    void nonAdminIsForbiddenAndNoMailIsSent() {
        when(userRepository.findByEmailIgnoreCase("focal@rra.gov.rw"))
                .thenReturn(Optional.of(user(Role.DEPARTMENTAL_STAFF, "focal@rra.gov.rw")));

        ResponseEntity<?> response = controller.sendSelfTest("focal@rra.gov.rw");

        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
        assertTrue(((ApiError) response.getBody()).getMessage().contains("Only ADMIN"));
        verifyNoInteractions(emailService);
    }

    @Test
    void unknownPrincipalIsUnauthorized() {
        when(userRepository.findByEmailIgnoreCase("ghost@nowhere.test")).thenReturn(Optional.empty());

        assertEquals(HttpStatus.UNAUTHORIZED, controller.sendSelfTest("ghost@nowhere.test").getStatusCode());
        verify(userRepository, never()).findByEmail("ghost@nowhere.test");
    }

    @Test
    void deletedAdminIsUnauthorizedAndNoMailIsSent() {
        User deletedAdmin = user(Role.ADMIN, "admin@gmail.com");
        deletedAdmin.setIsDeleted(true);
        when(userRepository.findByEmailIgnoreCase("admin@gmail.com"))
                .thenReturn(Optional.of(deletedAdmin));

        ResponseEntity<?> response = controller.sendSelfTest("admin@gmail.com");

        assertEquals(HttpStatus.UNAUTHORIZED, response.getStatusCode());
        verifyNoInteractions(emailService);
    }

    @Test
    void disabledDeliveryIsReportedWithoutSending() {
        when(userRepository.findByEmailIgnoreCase("admin@gmail.com"))
                .thenReturn(Optional.of(user(Role.ADMIN, "admin@gmail.com")));
        when(emailService.isMailEnabled()).thenReturn(false);

        ResponseEntity<?> response = controller.sendSelfTest("admin@gmail.com");
        MailSelfTestResponse body = body(response);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertFalse(body.sent());
        assertEquals("DISABLED", body.status());
        verify(emailService, never()).sendTestEmail(org.mockito.ArgumentMatchers.anyString());
    }

    @Test
    void successfulSendGoesOnlyToAdminsOwnEmail() {
        when(userRepository.findByEmailIgnoreCase("admin@gmail.com"))
                .thenReturn(Optional.of(user(Role.ADMIN, "admin@gmail.com")));
        when(emailService.isMailEnabled()).thenReturn(true);
        when(emailService.sendTestEmail("admin@gmail.com")).thenReturn(true);

        MailSelfTestResponse body = body(controller.sendSelfTest("admin@gmail.com"));

        assertTrue(body.sent());
        assertEquals("SENT", body.status());
        assertEquals("admin@gmail.com", body.recipient());
        verify(emailService).sendTestEmail("admin@gmail.com");
    }

    @Test
    void failedSendReportsGenericFailureWithoutSmtpDetails() {
        when(userRepository.findByEmailIgnoreCase("admin@gmail.com"))
                .thenReturn(Optional.of(user(Role.ADMIN, "admin@gmail.com")));
        when(emailService.isMailEnabled()).thenReturn(true);
        when(emailService.sendTestEmail("admin@gmail.com")).thenReturn(false);

        MailSelfTestResponse body = body(controller.sendSelfTest("admin@gmail.com"));

        assertFalse(body.sent());
        assertEquals("FAILED", body.status());
        String message = body.message();
        assertFalse(message.contains("smtp-relay"));
        assertFalse(message.contains("password"));
    }
}
