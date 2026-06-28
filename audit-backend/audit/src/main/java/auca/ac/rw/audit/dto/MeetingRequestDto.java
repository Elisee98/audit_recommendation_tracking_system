package auca.ac.rw.audit.dto;

import auca.ac.rw.audit.model.MeetingRequest;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class MeetingRequestDto {
    private Long auditRecommendationId; // Optional
    @NotBlank(message = "Recipient email is required")
    private String recipientEmail;
    private String recipientName;
    @NotBlank(message = "Meeting subject is required")
    private String meetingSubject;
    private String meetingDescription;
    @NotBlank(message = "Meeting type is required")
    private MeetingRequest.MeetingType meetingType;
    private LocalDateTime proposedDateTime;
}

