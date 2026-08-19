package rra.gov.rw.audit.dto;

import rra.gov.rw.audit.model.MeetingRequest;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MeetingRequestResponse {
    private Long id;
    private Long auditRecommendationId;
    private String recipientEmail;
    private String recipientName;
    private String meetingSubject;
    private String meetingDescription;
    private MeetingRequest.MeetingType meetingType;
    private LocalDateTime proposedDateTime;
    private String requestedBy;
    private String requesterName;
    private MeetingRequest.MeetingStatus status;
    private LocalDateTime createdAt;
    private LocalDateTime counterProposedDateTime;
    private LocalDateTime respondedAt;
}

