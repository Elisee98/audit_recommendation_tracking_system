package rra.gov.rw.audit.dto;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class RequesterMeetingActionDto {
    /** ACCEPT_RESCHEDULE or PROPOSE_NEW_TIME */
    private String action;
    /** Required when action == PROPOSE_NEW_TIME */
    private LocalDateTime newProposedDateTime;
}
