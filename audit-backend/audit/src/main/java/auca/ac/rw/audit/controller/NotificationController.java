package auca.ac.rw.audit.controller;

import auca.ac.rw.audit.dto.NotificationResponse;
import auca.ac.rw.audit.service.NotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class NotificationController {
    private final NotificationService notificationService;

    @GetMapping("/{recipientEmail}")
    public ResponseEntity<List<NotificationResponse>> getNotifications(@PathVariable String recipientEmail) {
        List<NotificationResponse> notifications = notificationService.getNotificationsByRecipient(recipientEmail);
        return ResponseEntity.ok(notifications);
    }

    @GetMapping("/{recipientEmail}/unread")
    public ResponseEntity<List<NotificationResponse>> getUnreadNotifications(@PathVariable String recipientEmail) {
        List<NotificationResponse> notifications = notificationService.getUnreadNotificationsByRecipient(recipientEmail);
        return ResponseEntity.ok(notifications);
    }

    @GetMapping("/{recipientEmail}/unread-count")
    public ResponseEntity<Long> getUnreadCount(@PathVariable String recipientEmail) {
        Long count = notificationService.getUnreadCount(recipientEmail);
        return ResponseEntity.ok(count);
    }

    @PutMapping("/{notificationId}/read")
    public ResponseEntity<Void> markAsRead(@PathVariable Long notificationId) {
        notificationService.markAsRead(notificationId);
        return ResponseEntity.ok().build();
    }

    @PutMapping("/{recipientEmail}/read-all")
    public ResponseEntity<Void> markAllAsRead(@PathVariable String recipientEmail) {
        notificationService.markAllAsRead(recipientEmail);
        return ResponseEntity.ok().build();
    }
}

