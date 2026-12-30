package com.rra.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Collections;

import com.rra.notification.controller.AdminMailController;
import com.rra.notification.controller.NotificationController;
import com.rra.notification.dto.NotificationResponse;
import com.rra.notification.logging.GlobalExceptionHandler;
import com.rra.notification.security.CurrentUserArgumentResolver;
import com.rra.notification.security.NotificationAccessPolicy;
import com.rra.notification.service.EmailService;
import com.rra.notification.service.NotificationService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/**
 * Permission matrix for notification endpoints: ownership enforcement on
 * notifications and the ADMIN-only mail self-test, through the real
 * NotificationAccessPolicy and GlobalExceptionHandler.
 */
class NotificationControllerSecurityTest {

    private MockMvc notificationsMockMvc;
    private MockMvc adminMailMockMvc;
    private NotificationService notificationService;
    private EmailService emailService;

    @BeforeEach
    void setUp() {
        notificationService = mock(NotificationService.class);
        emailService = mock(EmailService.class);
        NotificationController controller = new NotificationController(
                notificationService, new NotificationAccessPolicy());
        notificationsMockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .setCustomArgumentResolvers(new CurrentUserArgumentResolver())
                .build();
        AdminMailController adminMailController = new AdminMailController(
                emailService, new NotificationAccessPolicy());
        adminMailMockMvc = MockMvcBuilders.standaloneSetup(adminMailController)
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
                "staff@rra.gov.rw", null, Collections.singleton(authority));
        SecurityContextHolder.getContext().setAuthentication(auth);
    }

    private NotificationResponse notificationFor(String recipientEmail) {
        NotificationResponse notification = new NotificationResponse();
        notification.setId(9L);
        notification.setRecipientEmail(recipientEmail);
        return notification;
    }

    @Test
    void ownNotificationsVisible() throws Exception {
        authenticate("DEPARTMENTAL_STAFF");
        when(notificationService.findByRecipient("staff@rra.gov.rw"))
                .thenReturn(java.util.List.of(notificationFor("staff@rra.gov.rw")));
        notificationsMockMvc.perform(get("/api/notifications/staff@rra.gov.rw")
                        .header("X-User-Email", "staff@rra.gov.rw"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].recipientEmail").value("staff@rra.gov.rw"));
    }

    @Test
    void cannotFetchOthersNotifications() throws Exception {
        authenticate("DEPARTMENTAL_STAFF");
        notificationsMockMvc.perform(get("/api/notifications/other@rra.gov.rw")
                        .header("X-User-Email", "staff@rra.gov.rw"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("FORBIDDEN"));
    }

    @Test
    void cannotReadOthersUnreadCount() throws Exception {
        authenticate("DEPARTMENTAL_STAFF");
        notificationsMockMvc.perform(get("/api/notifications/other@rra.gov.rw/unread-count")
                        .header("X-User-Email", "staff@rra.gov.rw"))
                .andExpect(status().isForbidden());
    }

    @Test
    void markOwnNotificationReadAllowed() throws Exception {
        authenticate("DEPARTMENTAL_STAFF");
        when(notificationService.findById(9L)).thenReturn(notificationFor("staff@rra.gov.rw"));
        when(notificationService.markRead(9L)).thenReturn(notificationFor("staff@rra.gov.rw"));
        notificationsMockMvc.perform(put("/api/notifications/9/read")
                        .header("X-User-Email", "staff@rra.gov.rw"))
                .andExpect(status().isOk());
    }

    @Test
    void cannotMarkOthersNotificationRead() throws Exception {
        authenticate("DEPARTMENTAL_STAFF");
        when(notificationService.findById(9L)).thenReturn(notificationFor("other@rra.gov.rw"));
        notificationsMockMvc.perform(put("/api/notifications/9/read")
                        .header("X-User-Email", "staff@rra.gov.rw"))
                .andExpect(status().isForbidden());
    }

    @Test
    void cannotMarkAllReadForOthers() throws Exception {
        authenticate("DEPARTMENTAL_STAFF");
        notificationsMockMvc.perform(put("/api/notifications/other@rra.gov.rw/read-all")
                        .header("X-User-Email", "staff@rra.gov.rw"))
                .andExpect(status().isForbidden());
    }

    @Test
    void ownUnreadNotificationsAllowed() throws Exception {
        authenticate("DEPARTMENTAL_STAFF");
        notificationsMockMvc.perform(get("/api/notifications/staff@rra.gov.rw/unread")
                        .header("X-User-Email", "staff@rra.gov.rw"))
                .andExpect(status().isOk());
    }

    @Test
    void unauthenticatedCannotFetchOthersNotifications() throws Exception {
        notificationsMockMvc.perform(get("/api/notifications/other@rra.gov.rw")
                        .header("X-User-Email", "staff@rra.gov.rw"))
                .andExpect(status().isForbidden());
    }

    // ── ADMIN-only mail self-test ──

    @Test
    void auditorCannotSendMailSelfTest() throws Exception {
        authenticate("INTERNAL_AUDITOR");
        adminMailMockMvc.perform(post("/api/admin/mail/test")
                        .header("X-User-Email", "staff@rra.gov.rw"))
                .andExpect(status().isForbidden());
    }

    @Test
    void departmentStaffCannotSendMailSelfTest() throws Exception {
        authenticate("DEPARTMENTAL_STAFF");
        adminMailMockMvc.perform(post("/api/admin/mail/test")
                        .header("X-User-Email", "staff@rra.gov.rw"))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminCanSendMailSelfTest() throws Exception {
        authenticate("ADMIN");
        adminMailMockMvc.perform(post("/api/admin/mail/test")
                        .header("X-User-Email", "admin@rra.gov.rw"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("queued"));
        verify(emailService).sendAsync(
                org.mockito.ArgumentMatchers.eq("admin@rra.gov.rw"),
                org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.anyString());
    }

    @Test
    void policyTreatsOnlyAdminAsAdmin() {
        authenticate("ADMIN");
        assertThat(new NotificationAccessPolicy().isAdmin()).isTrue();
        clearSecurityContext();
        authenticate("DIRECTOR_IA");
        assertThat(new NotificationAccessPolicy().isAdmin()).isFalse();
    }
}