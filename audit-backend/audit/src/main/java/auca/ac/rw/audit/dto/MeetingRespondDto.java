package auca.ac.rw.audit.dto;

import auca.ac.rw.audit.model.MeetingRequest;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class MeetingRespondDto {
    /** ACCEPTED, REJECTED, or RESCHEDULED */
    private MeetingRequest.MeetingStatus status;
    /** Required when status == RESCHEDULED */
    private LocalDateTime counterProposedDateTime;
}
