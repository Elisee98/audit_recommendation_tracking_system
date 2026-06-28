package auca.ac.rw.audit.controller;

import auca.ac.rw.audit.dto.MeetingRequestDto;
import auca.ac.rw.audit.dto.MeetingRequestResponse;
import auca.ac.rw.audit.model.MeetingRequest;
import auca.ac.rw.audit.service.MeetingRequestService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/meeting-requests")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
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
    public ResponseEntity<List<MeetingRequestResponse>> getMeetingRequestsByRecipient(@PathVariable String recipientEmail) {
        List<MeetingRequestResponse> requests = meetingRequestService.getMeetingRequestsByRecipient(recipientEmail);
        return ResponseEntity.ok(requests);
    }
    
    @GetMapping("/requester/{requestedBy}")
    public ResponseEntity<List<MeetingRequestResponse>> getMeetingRequestsByRequester(@PathVariable String requestedBy) {
        List<MeetingRequestResponse> requests = meetingRequestService.getMeetingRequestsByRequester(requestedBy);
        return ResponseEntity.ok(requests);
    }
    
    @GetMapping("/recommendation/{recommendationId}")
    public ResponseEntity<List<MeetingRequestResponse>> getMeetingRequestsByRecommendationId(@PathVariable Long recommendationId) {
        List<MeetingRequestResponse> requests = meetingRequestService.getMeetingRequestsByRecommendationId(recommendationId);
        return ResponseEntity.ok(requests);
    }
}

