package rra.gov.rw.audit.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.web.servlet.MockMvc;
import rra.gov.rw.audit.config.GlobalExceptionHandler;
import rra.gov.rw.audit.config.SecurityConfig;
import rra.gov.rw.audit.config.WebMvcConfig;
import rra.gov.rw.audit.security.CurrentUserArgumentResolver;
import rra.gov.rw.audit.security.JwtAuthFilter;
import rra.gov.rw.audit.security.JwtUtil;
import rra.gov.rw.audit.service.NotificationService;

import java.util.List;

import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(NotificationController.class)
@Import({
        SecurityConfig.class,
        JwtAuthFilter.class,
        CurrentUserArgumentResolver.class,
        WebMvcConfig.class,
        GlobalExceptionHandler.class
})
class NotificationSecurityIntegrationTest {

    private static final String OWNER_EMAIL = "owner@rra.gov.rw";
    private static final String OTHER_EMAIL = "other@rra.gov.rw";
    private static final String VALID_TOKEN = "valid-owner-token";

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private NotificationService notificationService;

    @MockBean
    private JwtUtil jwtUtil;

    @Test
    void anonymousNotificationRequestReturnsUnauthorized() throws Exception {
        mockMvc.perform(get("/api/notifications/{recipientEmail}", OWNER_EMAIL))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(notificationService);
    }

    @Test
    void ownerCanReadOwnNotificationsThroughJwtFilter() throws Exception {
        authenticateOwner();
        when(notificationService.getNotificationsByRecipient(OWNER_EMAIL, OWNER_EMAIL))
                .thenReturn(List.of());

        mockMvc.perform(get("/api/notifications/{recipientEmail}", OWNER_EMAIL)
                        .header("Authorization", "Bearer " + VALID_TOKEN))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));

        verify(notificationService).getNotificationsByRecipient(OWNER_EMAIL, OWNER_EMAIL);
    }

    @Test
    void ownerReceivesExistingUnreadCountContract() throws Exception {
        authenticateOwner();
        when(notificationService.getUnreadCount(OWNER_EMAIL, OWNER_EMAIL)).thenReturn(3L);

        mockMvc.perform(get("/api/notifications/{recipientEmail}/unread-count", OWNER_EMAIL)
                        .header("Authorization", "Bearer " + VALID_TOKEN))
                .andExpect(status().isOk())
                .andExpect(content().string("3"));
    }

    @Test
    void ownerCanMarkAllOwnNotificationsRead() throws Exception {
        authenticateOwner();

        mockMvc.perform(put("/api/notifications/{recipientEmail}/read-all", OWNER_EMAIL)
                        .header("Authorization", "Bearer " + VALID_TOKEN))
                .andExpect(status().isOk())
                .andExpect(content().string(""));

        verify(notificationService).markAllAsRead(OWNER_EMAIL, OWNER_EMAIL);
    }

    @Test
    void verifiedCrossUserReadReturnsForbidden() throws Exception {
        authenticateOwner();
        when(notificationService.getNotificationsByRecipient(OTHER_EMAIL, OWNER_EMAIL))
                .thenThrow(accessDenied());

        mockMvc.perform(get("/api/notifications/{recipientEmail}", OTHER_EMAIL)
                        .header("Authorization", "Bearer " + VALID_TOKEN))
                .andExpect(status().isForbidden());
    }

    @Test
    void verifiedCrossUserUnreadListReturnsForbidden() throws Exception {
        authenticateOwner();
        when(notificationService.getUnreadNotificationsByRecipient(OTHER_EMAIL, OWNER_EMAIL))
                .thenThrow(accessDenied());

        mockMvc.perform(get("/api/notifications/{recipientEmail}/unread", OTHER_EMAIL)
                        .header("Authorization", "Bearer " + VALID_TOKEN))
                .andExpect(status().isForbidden());
    }

    @Test
    void verifiedCrossUserUnreadCountReturnsForbidden() throws Exception {
        authenticateOwner();
        when(notificationService.getUnreadCount(OTHER_EMAIL, OWNER_EMAIL))
                .thenThrow(accessDenied());

        mockMvc.perform(get("/api/notifications/{recipientEmail}/unread-count", OTHER_EMAIL)
                        .header("Authorization", "Bearer " + VALID_TOKEN))
                .andExpect(status().isForbidden());
    }

    @Test
    void verifiedCrossUserMarkAllReturnsForbidden() throws Exception {
        authenticateOwner();
        doThrow(accessDenied()).when(notificationService).markAllAsRead(OTHER_EMAIL, OWNER_EMAIL);

        mockMvc.perform(put("/api/notifications/{recipientEmail}/read-all", OTHER_EMAIL)
                        .header("Authorization", "Bearer " + VALID_TOKEN))
                .andExpect(status().isForbidden());
    }

    @Test
    void verifiedOwnerCanMarkOwnNotificationRead() throws Exception {
        authenticateOwner();

        mockMvc.perform(put("/api/notifications/{notificationId}/read", 41L)
                        .header("Authorization", "Bearer " + VALID_TOKEN))
                .andExpect(status().isOk())
                .andExpect(content().string(""));

        verify(notificationService).markAsRead(41L, OWNER_EMAIL);
    }

    @Test
    void verifiedCrossUserNotificationMutationReturnsForbidden() throws Exception {
        authenticateOwner();
        doThrow(accessDenied()).when(notificationService).markAsRead(42L, OWNER_EMAIL);

        mockMvc.perform(put("/api/notifications/{notificationId}/read", 42L)
                        .header("Authorization", "Bearer " + VALID_TOKEN))
                .andExpect(status().isForbidden());
    }

    @Test
    void forgedUserHeaderCannotOverrideJwtIdentity() throws Exception {
        authenticateOwner();
        when(notificationService.getNotificationsByRecipient(OTHER_EMAIL, OWNER_EMAIL))
                .thenThrow(accessDenied());

        mockMvc.perform(get("/api/notifications/{recipientEmail}", OTHER_EMAIL)
                        .header("Authorization", "Bearer " + VALID_TOKEN)
                        .header("X-User-Email", OTHER_EMAIL))
                .andExpect(status().isForbidden());

        verify(notificationService).getNotificationsByRecipient(OTHER_EMAIL, OWNER_EMAIL);
    }

    private void authenticateOwner() {
        when(jwtUtil.isValid(VALID_TOKEN)).thenReturn(true);
        when(jwtUtil.extractEmail(VALID_TOKEN)).thenReturn(OWNER_EMAIL);
    }

    private AccessDeniedException accessDenied() {
        return new AccessDeniedException("You may only access your own notifications");
    }
}
