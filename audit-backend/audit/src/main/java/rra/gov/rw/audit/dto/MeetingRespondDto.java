package rra.gov.rw.audit.dto;

import rra.gov.rw.audit.model.MeetingRequest;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class MeetingRespondDto {
    /** ACCEPTED, REJECTED, or RESCHEDULED */
    private MeetingRequest.MeetingStatus status;
    /** Required when status == RESCHEDULED */
    private LocalDateTime counterProposedDateTime;
}
