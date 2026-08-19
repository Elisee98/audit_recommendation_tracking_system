package rra.gov.rw.audit.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "reminders")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Reminder {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "audit_recommendation_id", nullable = false)
    private Long auditRecommendationId;

    @Column(name = "recipient_email", nullable = false)
    private String recipientEmail;

    @Column(name = "recipient_name")
    private String recipientName;

    @Column(name = "reminder_message", nullable = false, columnDefinition = "TEXT")
    private String reminderMessage;

    @Column(name = "sent_by", nullable = false)
    private String sentBy; // Email of the user who sent the reminder

    @Column(name = "sender_name")
    private String senderName;

    @Column(name = "sent_at", nullable = false)
    private LocalDateTime sentAt;

    @Column(name = "email_sent", nullable = false)
    private Boolean emailSent = false;

    @PrePersist
    protected void onCreate() {
        if (sentAt == null) {
            sentAt = LocalDateTime.now();
        }
        if (emailSent == null) {
            emailSent = false;
        }
    }
}

