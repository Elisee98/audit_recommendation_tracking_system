package auca.ac.rw.audit.controller;

import auca.ac.rw.audit.dto.MeetingRequestDto;
import auca.ac.rw.audit.dto.MeetingRequestResponse;
import auca.ac.rw.audit.dto.MeetingRespondDto;
import auca.ac.rw.audit.dto.RequesterMeetingActionDto;
import auca.ac.rw.audit.model.MeetingRequest;
import auca.ac.rw.audit.service.MeetingRequestService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/meeting-requests")
@RequiredArgsConstructor
public class MeetingRequestController {
    private final MeetingRequestService meetingRequestService;
    
    @PostMapping
    public ResponseEntity<MeetingRequestResponse> createMeetingRequest(
            @RequestBody MeetingRequestDto request,
            @RequestHeader(value = "X-User-Email", required = false) String userEmail) {
        MeetingRequestResponse response = meetingRequestService.createMeetingRequest(request, userEmail);
        return ResponseEntity.ok(response);
    }
    
    @PutMapping("/{meetingRequestId}/status")
    public ResponseEntity<MeetingRequestResponse> updateMeetingStatus(
            @PathVariable Long meetingRequestId,
            @RequestParam("status") MeetingRequest.MeetingStatus status,
            @RequestHeader(value = "X-User-Email", required = false) String userEmail) {
        MeetingRequestResponse response = meetingRequestService.updateMeetingStatus(meetingRequestId, status, userEmail);
        return ResponseEntity.ok(response);
    }
    
    @GetMapping("/recipient/{recipientEmail}")
    public ResponseEntity<List<MeetingRequestResponse>> getMeetingRequestsByRecipient(
            @PathVariable String recipientEmail,
            @RequestHeader(value = "X-User-Email", required = false) String userEmail) {
        List<MeetingRequestResponse> requests = meetingRequestService.getMeetingRequestsByRecipient(recipientEmail, userEmail);
        return ResponseEntity.ok(requests);
    }
    
    @GetMapping("/requester/{requestedBy}")
    public ResponseEntity<List<MeetingRequestResponse>> getMeetingRequestsByRequester(
            @PathVariable String requestedBy,
            @RequestHeader(value = "X-User-Email", required = false) String userEmail) {
        List<MeetingRequestResponse> requests = meetingRequestService.getMeetingRequestsByRequester(requestedBy, userEmail);
        return ResponseEntity.ok(requests);
    }
    
    @GetMapping("/recommendation/{recommendationId}")
    public ResponseEntity<List<MeetingRequestResponse>> getMeetingRequestsByRecommendationId(
            @PathVariable Long recommendationId,
            @RequestHeader(value = "X-User-Email", required = false) String userEmail) {
        List<MeetingRequestResponse> requests = meetingRequestService.getMeetingRequestsByRecommendationId(recommendationId, userEmail);
        return ResponseEntity.ok(requests);
    }

    /** Recipient: accept, reject, or reschedule (with a counter-proposed time). */
    @PutMapping("/{meetingRequestId}/respond")
    public ResponseEntity<MeetingRequestResponse> respondToMeeting(
            @PathVariable Long meetingRequestId,
            @RequestBody MeetingRespondDto dto,
            @RequestHeader(value = "X-User-Email", required = false) String userEmail) {
        MeetingRequestResponse response = meetingRequestService.respondToMeeting(meetingRequestId, dto, userEmail);
        return ResponseEntity.ok(response);
    }

    /** Requester: accept the counter-proposed time, or propose a new time (sends meeting back to PENDING). */
    @PutMapping("/{meetingRequestId}/requester-action")
    public ResponseEntity<MeetingRequestResponse> requesterAction(
            @PathVariable Long meetingRequestId,
            @RequestBody RequesterMeetingActionDto dto,
            @RequestHeader(value = "X-User-Email", required = false) String userEmail) {
        MeetingRequestResponse response = meetingRequestService.requesterAction(meetingRequestId, dto, userEmail);
        return ResponseEntity.ok(response);
    }
}

