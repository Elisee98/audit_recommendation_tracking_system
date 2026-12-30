package com.rra.audit.controller;

import java.util.List;

import com.rra.audit.dto.ReminderRequest;
import com.rra.audit.dto.ReminderResponse;
import com.rra.common.security.CurrentUser;
import com.rra.audit.service.ReminderService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/reminders")
public class ReminderController {

    private final ReminderService service;

    public ReminderController(ReminderService service) {
        this.service = service;
    }

    @PostMapping("/{recommendationId}")
    public ResponseEntity<ReminderResponse> sendReminder(
            @PathVariable Long recommendationId,
            @RequestBody ReminderRequest request,
            @CurrentUser String userEmail,
            @RequestHeader(value = "Authorization", required = false) String authToken) {
        return ResponseEntity.ok(service.sendReminder(recommendationId, request, userEmail, authToken));
    }

    @GetMapping("/recommendation/{recommendationId}")
    public ResponseEntity<List<ReminderResponse>> getRemindersByRecommendationId(
            @PathVariable Long recommendationId,
            @CurrentUser String userEmail,
            @RequestHeader(value = "Authorization", required = false) String authToken) {
        return ResponseEntity.ok(service.getRemindersByRecommendationId(recommendationId, userEmail, authToken));
    }

    @GetMapping("/recipient/{recipientEmail}")
    public ResponseEntity<List<ReminderResponse>> getRemindersByRecipient(
            @PathVariable String recipientEmail,
            @CurrentUser String userEmail,
            @RequestHeader(value = "Authorization", required = false) String authToken) {
        return ResponseEntity.ok(service.getRemindersByRecipient(recipientEmail, userEmail, authToken));
    }
}