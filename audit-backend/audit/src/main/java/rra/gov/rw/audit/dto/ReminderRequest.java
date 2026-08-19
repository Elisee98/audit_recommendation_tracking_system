package rra.gov.rw.audit.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class ReminderRequest {
    @NotBlank(message = "Recipient email is required")
    private String recipientEmail;
    private String recipientName;
    @NotBlank(message = "Reminder message is required")
    private String reminderMessage;
}

