package rra.gov.rw.audit.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class NotificationResponse {
    private Long id;
    private String recipientEmail;
    private String recipientName;
    private String recipientRole;
    private String title;
    private String message;
    private String notificationType;
    private Long recommendationId;
    private String recommendationNumber;
    /** Present for {@code STANDALONE_EVIDENCE_SUBMITTED} — click opens audit entry to create a recommendation. */
    private Long evidenceId;
    private Boolean isRead;
    private Boolean emailSent;
    private LocalDateTime createdAt;
}

