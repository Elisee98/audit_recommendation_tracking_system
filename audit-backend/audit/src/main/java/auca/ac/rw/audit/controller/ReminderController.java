package auca.ac.rw.audit.controller;

import auca.ac.rw.audit.dto.ReminderRequest;
import auca.ac.rw.audit.model.Reminder;
import auca.ac.rw.audit.service.ReminderService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/reminders")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class ReminderController {
    private final ReminderService reminderService;
    
    @PostMapping("/{recommendationId}")
    public ResponseEntity<Reminder> sendReminder(
            @PathVariable Long recommendationId,
            @RequestBody ReminderRequest request,
            @RequestHeader(value = "X-User-Email", required = false) String userEmail) {
        Reminder reminder = reminderService.sendReminder(recommendationId, request, userEmail);
        return ResponseEntity.ok(reminder);
    }
    
    @GetMapping("/recommendation/{recommendationId}")
    public ResponseEntity<List<Reminder>> getRemindersByRecommendationId(@PathVariable Long recommendationId) {
        List<Reminder> reminders = reminderService.getRemindersByRecommendationId(recommendationId);
        return ResponseEntity.ok(reminders);
    }
    
    @GetMapping("/recipient/{recipientEmail}")
    public ResponseEntity<List<Reminder>> getRemindersByRecipient(@PathVariable String recipientEmail) {
        List<Reminder> reminders = reminderService.getRemindersByRecipient(recipientEmail);
        return ResponseEntity.ok(reminders);
    }
}

