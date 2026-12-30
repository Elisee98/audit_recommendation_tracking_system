package com.rra.notification.controller;

import java.util.Map;

import com.rra.notification.security.CurrentUser;
import com.rra.notification.security.NotificationAccessPolicy;
import com.rra.notification.service.EmailService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/mail")
public class AdminMailController {

    private final EmailService emailService;
    private final NotificationAccessPolicy accessPolicy;

    public AdminMailController(EmailService emailService, NotificationAccessPolicy accessPolicy) {
        this.emailService = emailService;
        this.accessPolicy = accessPolicy;
    }

    @PostMapping("/test")
    public ResponseEntity<Map<String, Object>> sendSelfTest(
            @CurrentUser String userEmail) {
        accessPolicy.requireAdmin();
        emailService.sendAsync(userEmail, "ARTS mail configuration test", "Mail configuration test requested.");
        return ResponseEntity.ok(Map.of("recipient", userEmail, "status", "queued"));
    }
}