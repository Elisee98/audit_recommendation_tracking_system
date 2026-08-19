package rra.gov.rw.audit.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "meeting_requests")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class MeetingRequest {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "audit_recommendation_id")
    private Long auditRecommendationId; // Optional - can be for specific recommendation or general

    @Column(name = "recipient_email", nullable = false)
    private String recipientEmail;

    @Column(name = "recipient_name")
    private String recipientName;

    @Column(name = "meeting_subject", nullable = false)
    private String meetingSubject;

    @Column(name = "meeting_description", columnDefinition = "TEXT")
    private String meetingDescription;

    @Column(name = "meeting_type", nullable = false)
    @Enumerated(EnumType.STRING)
    private MeetingType meetingType;

    @Column(name = "proposed_date_time")
    private LocalDateTime proposedDateTime;

    @Column(name = "requested_by", nullable = false)
    private String requestedBy; // Email of the user who requested

    @Column(name = "requester_name")
    private String requesterName;

    @Column(name = "status", nullable = false)
    @Enumerated(EnumType.STRING)
    private MeetingStatus status = MeetingStatus.PENDING;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "email_sent", nullable = false)
    private Boolean emailSent = false;

    /** New time proposed by the recipient when rescheduling. */
    @Column(name = "counter_proposed_date_time")
    private LocalDateTime counterProposedDateTime;

    /** When the recipient last responded. */
    @Column(name = "responded_at")
    private LocalDateTime respondedAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
        if (status == null) {
            status = MeetingStatus.PENDING;
        }
        if (emailSent == null) {
            emailSent = false;
        }
    }

    public enum MeetingType {
        PHYSICAL,
        VIRTUAL
    }

    public enum MeetingStatus {
        PENDING,
        ACCEPTED,
        REJECTED,
        RESCHEDULED,
        COMPLETED,
        CANCELLED
    }
}

