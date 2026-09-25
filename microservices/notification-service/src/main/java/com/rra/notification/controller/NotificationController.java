package com.rra.notification.controller;

import java.util.List;

import com.rra.notification.dto.NotificationRequest;
import com.rra.notification.dto.NotificationResponse;
import com.rra.notification.security.CurrentUser;
import com.rra.notification.security.NotificationAccessPolicy;
import com.rra.notification.service.NotificationService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    private final NotificationService service;
    private final NotificationAccessPolicy accessPolicy;

    public NotificationController(NotificationService service, NotificationAccessPolicy accessPolicy) {
        this.service = service;
        this.accessPolicy = accessPolicy;
    }

    @PostMapping
    public ResponseEntity<NotificationResponse> create(@Valid @RequestBody NotificationRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(request));
    }

    @GetMapping
    public ResponseEntity<List<NotificationResponse>> findAll(@CurrentUser String userEmail) {
        return ResponseEntity.ok(service.findByRecipient(userEmail));
    }

    @GetMapping("/{recipientEmail:.+@.+}")
    public ResponseEntity<List<NotificationResponse>> findAllByRecipient(@PathVariable String recipientEmail,
                                                                          @CurrentUser String userEmail) {
        accessPolicy.requireOwnNotifications(recipientEmail, userEmail);
        return ResponseEntity.ok(service.findByRecipient(recipientEmail));
    }

    @GetMapping("/unread")
    public ResponseEntity<List<NotificationResponse>> findUnread(@CurrentUser String userEmail) {
        return ResponseEntity.ok(service.findUnread(userEmail));
    }

    @GetMapping("/{recipientEmail:.+@.+}/unread")
    public ResponseEntity<List<NotificationResponse>> findUnreadByRecipient(@PathVariable String recipientEmail,
                                                                             @CurrentUser String userEmail) {
        accessPolicy.requireOwnNotifications(recipientEmail, userEmail);
        return ResponseEntity.ok(service.findUnread(recipientEmail));
    }

    @GetMapping("/{recipientEmail:.+@.+}/unread-count")
    public ResponseEntity<Long> unreadCount(@PathVariable String recipientEmail, @CurrentUser String userEmail) {
        accessPolicy.requireOwnNotifications(recipientEmail, userEmail);
        return ResponseEntity.ok(service.countUnread(recipientEmail));
    }

    @GetMapping("/{id:\\d+}")
    public ResponseEntity<NotificationResponse> findById(@PathVariable Long id, @CurrentUser String userEmail) {
        NotificationResponse notification = service.findById(id);
        accessPolicy.requireOwnNotifications(notification.getRecipientEmail(), userEmail);
        return ResponseEntity.ok(notification);
    }

    @PutMapping("/{id:\\d+}/read")
    public ResponseEntity<NotificationResponse> markRead(@PathVariable Long id, @CurrentUser String userEmail) {
        accessPolicy.requireOwnNotifications(service.findById(id).getRecipientEmail(), userEmail);
        return ResponseEntity.ok(service.markRead(id));
    }

    @PostMapping("/{id:\\d+}/read")
    public ResponseEntity<NotificationResponse> markReadLegacy(@PathVariable Long id,
                                                               @CurrentUser String userEmail) {
        return markRead(id, userEmail);
    }

    @PutMapping("/{recipientEmail:.+@.+}/read-all")
    public ResponseEntity<Void> markAllRead(@PathVariable String recipientEmail, @CurrentUser String userEmail) {
        accessPolicy.requireOwnNotifications(recipientEmail, userEmail);
        service.markAllRead(recipientEmail);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> softDelete(@PathVariable Long id, @CurrentUser String userEmail) {
        accessPolicy.requireOwnNotifications(service.findById(id).getRecipientEmail(), userEmail);
        service.softDelete(id);
        return ResponseEntity.noContent().build();
    }
}