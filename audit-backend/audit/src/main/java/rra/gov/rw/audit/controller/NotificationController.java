package rra.gov.rw.audit.controller;

import rra.gov.rw.audit.dto.NotificationResponse;
import rra.gov.rw.audit.security.CurrentUser;
import rra.gov.rw.audit.service.NotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
public class NotificationController {
    private final NotificationService notificationService;

    @GetMapping("/{recipientEmail}")
    public ResponseEntity<List<NotificationResponse>> getNotifications(
            @PathVariable String recipientEmail,
            @CurrentUser String userEmail) {
        List<NotificationResponse> notifications = notificationService.getNotificationsByRecipient(recipientEmail, userEmail);
        return ResponseEntity.ok(notifications);
    }

    @GetMapping("/{recipientEmail}/unread")
    public ResponseEntity<List<NotificationResponse>> getUnreadNotifications(
            @PathVariable String recipientEmail,
            @CurrentUser String userEmail) {
        List<NotificationResponse> notifications = notificationService.getUnreadNotificationsByRecipient(recipientEmail, userEmail);
        return ResponseEntity.ok(notifications);
    }

    @GetMapping("/{recipientEmail}/unread-count")
    public ResponseEntity<Long> getUnreadCount(
            @PathVariable String recipientEmail,
            @CurrentUser String userEmail) {
        Long count = notificationService.getUnreadCount(recipientEmail, userEmail);
        return ResponseEntity.ok(count);
    }

    @PutMapping("/{notificationId}/read")
    public ResponseEntity<Void> markAsRead(
            @PathVariable Long notificationId,
            @CurrentUser String userEmail) {
        notificationService.markAsRead(notificationId, userEmail);
        return ResponseEntity.ok().build();
    }

    @PutMapping("/{recipientEmail}/read-all")
    public ResponseEntity<Void> markAllAsRead(
            @PathVariable String recipientEmail,
            @CurrentUser String userEmail) {
        notificationService.markAllAsRead(recipientEmail, userEmail);
        return ResponseEntity.ok().build();
    }
}

