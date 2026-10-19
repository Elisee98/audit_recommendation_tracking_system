package com.rra.audit.controller;

import java.util.List;

import com.rra.audit.dto.MeetingRequestDto;
import com.rra.audit.dto.MeetingRespondDto;
import com.rra.audit.dto.MeetingResponse;
import com.rra.audit.dto.RequesterMeetingActionDto;
import com.rra.audit.model.MeetingRequest;
import com.rra.common.security.CurrentUser;
import com.rra.audit.service.MeetingRequestService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/meeting-requests")
public class MeetingRequestController {

    private final MeetingRequestService service;

    public MeetingRequestController(MeetingRequestService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<MeetingResponse> createMeetingRequest(
            @RequestBody MeetingRequestDto request,
            @CurrentUser String userEmail,
            @RequestHeader(value = "Authorization", required = false) String authToken) {
        return ResponseEntity.ok(service.createMeetingRequest(request, userEmail, authToken));
    }

    @PutMapping("/{meetingRequestId}/status")
    public ResponseEntity<MeetingResponse> updateMeetingStatus(
            @PathVariable Long meetingRequestId,
            @RequestParam("status") MeetingRequest.MeetingStatus status,
            @CurrentUser String userEmail,
            @RequestHeader(value = "Authorization", required = false) String authToken) {
        return ResponseEntity.ok(service.updateMeetingStatus(meetingRequestId, status, userEmail, authToken));
    }

    @GetMapping("/recipient/{recipientEmail}")
    public ResponseEntity<List<MeetingResponse>> getMeetingRequestsByRecipient(
            @PathVariable String recipientEmail,
            @CurrentUser String userEmail,
            @RequestHeader(value = "Authorization", required = false) String authToken) {
        return ResponseEntity.ok(service.getMeetingRequestsByRecipient(recipientEmail, userEmail, authToken));
    }

    @GetMapping("/requester/{requestedBy}")
    public ResponseEntity<List<MeetingResponse>> getMeetingRequestsByRequester(
            @PathVariable String requestedBy,
            @CurrentUser String userEmail,
            @RequestHeader(value = "Authorization", required = false) String authToken) {
        return ResponseEntity.ok(service.getMeetingRequestsByRequester(requestedBy, userEmail, authToken));
    }

    @GetMapping("/recommendation/{recommendationId}")
    public ResponseEntity<List<MeetingResponse>> getMeetingRequestsByRecommendationId(
            @PathVariable Long recommendationId,
            @CurrentUser String userEmail,
            @RequestHeader(value = "Authorization", required = false) String authToken) {
        return ResponseEntity.ok(service.getMeetingRequestsByRecommendationId(recommendationId, userEmail, authToken));
    }

    @PutMapping("/{meetingRequestId}/respond")
    public ResponseEntity<MeetingResponse> respondToMeeting(
            @PathVariable Long meetingRequestId,
            @RequestBody MeetingRespondDto dto,
            @CurrentUser String userEmail,
            @RequestHeader(value = "Authorization", required = false) String authToken) {
        return ResponseEntity.ok(service.respondToMeeting(meetingRequestId, dto, userEmail, authToken));
    }

    @PutMapping("/{meetingRequestId}/requester-action")
    public ResponseEntity<MeetingResponse> requesterAction(
            @PathVariable Long meetingRequestId,
            @RequestBody RequesterMeetingActionDto dto,
            @CurrentUser String userEmail,
            @RequestHeader(value = "Authorization", required = false) String authToken) {
        return ResponseEntity.ok(service.requesterAction(meetingRequestId, dto, userEmail, authToken));
    }
}