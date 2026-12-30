package com.rra.audit.service;

import java.util.List;
import java.util.stream.Collectors;

import com.rra.audit.client.NotificationClient;
import com.rra.audit.dto.MeetingRequestDto;
import com.rra.audit.dto.MeetingRespondDto;
import com.rra.audit.dto.MeetingResponse;
import com.rra.audit.dto.RequesterMeetingActionDto;
import com.rra.audit.exception.BusinessRuleException;
import com.rra.audit.exception.ResourceNotFoundException;
import com.rra.audit.model.AuditRecommendation;
import com.rra.audit.model.MeetingRequest;
import com.rra.audit.model.UserInfo;
import com.rra.audit.repository.AuditRecommendationRepository;
import com.rra.audit.repository.MeetingRequestRepository;
import com.rra.audit.util.PermissionUtil;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class MeetingRequestService {

    private final MeetingRequestRepository meetingRequestRepository;
    private final AuditRecommendationRepository auditRecommendationRepository;
    private final CurrentUserContext currentUserContext;
    private final NotificationClient notificationClient;
    private final AuditLogService auditLogService;

    public MeetingRequestService(MeetingRequestRepository meetingRequestRepository,
                                 AuditRecommendationRepository auditRecommendationRepository,
                                 CurrentUserContext currentUserContext,
                                 NotificationClient notificationClient,
                                 AuditLogService auditLogService) {
        this.meetingRequestRepository = meetingRequestRepository;
        this.auditRecommendationRepository = auditRecommendationRepository;
        this.currentUserContext = currentUserContext;
        this.notificationClient = notificationClient;
        this.auditLogService = auditLogService;
    }

    public MeetingResponse createMeetingRequest(MeetingRequestDto request, String userEmail, String authToken) {
        if (request.getAuditRecommendationId() != null) {
            auditRecommendationRepository.findById(request.getAuditRecommendationId())
                    .orElseThrow(() -> new ResourceNotFoundException("Recommendation not found"));
        }

        UserInfo user = currentUserContext.requireUser(userEmail, authToken);

        if (!PermissionUtil.canRequestMeetings(user)) {
            throw new BusinessRuleException("You do not have permission to request meetings");
        }

        MeetingRequest meetingRequest = new MeetingRequest();
        meetingRequest.setAuditRecommendationId(request.getAuditRecommendationId());
        meetingRequest.setRecipientEmail(request.getRecipientEmail());
        meetingRequest.setRecipientName(request.getRecipientEmail());
        meetingRequest.setMeetingSubject(request.getMeetingSubject());
        meetingRequest.setMeetingDescription(request.getMeetingDescription());
        meetingRequest.setMeetingType(parseMeetingType(request.getMeetingType()));
        meetingRequest.setProposedDateTime(request.getProposedDateTime());
        meetingRequest.setRequestedBy(user.getEmail());
        meetingRequest.setRequesterName(user.getUserId());
        meetingRequest.setStatus(MeetingRequest.MeetingStatus.PENDING);
        meetingRequest.setEmailSent(false);

        meetingRequest = meetingRequestRepository.save(meetingRequest);

        // Best-effort recipient notification + audit trail (mail failures never block).
        try {
            notificationClient.notifyMeetingRequested(meetingRequest.getRecipientEmail(),
                    meetingRequest.getMeetingSubject(), meetingRequest.getAuditRecommendationId(),
                    meetingRequest.getProposedDateTime() != null
                            ? meetingRequest.getProposedDateTime().toString() : null,
                    authToken);
            meetingRequest.setEmailSent(true);
            meetingRequest = meetingRequestRepository.save(meetingRequest);
        } catch (Exception ignored) {
        }
        auditLogService.log(user.getEmail(), "MEETING_REQUESTED",
                "/api/meeting-requests", "POST", null, null, 200,
                "Meeting '" + meetingRequest.getMeetingSubject() + "' requested to "
                        + meetingRequest.getRecipientEmail(), null);
        return mapToResponse(meetingRequest);
    }

    public MeetingResponse updateMeetingStatus(Long meetingRequestId, MeetingRequest.MeetingStatus status,
                                               String userEmail, String authToken) {
        MeetingRequest meetingRequest = meetingRequestRepository.findById(meetingRequestId)
                .orElseThrow(() -> new ResourceNotFoundException("Meeting request not found"));

        if (!meetingRequest.getRecipientEmail().equals(userEmail)) {
            throw new BusinessRuleException("You do not have permission to update this meeting request");
        }

        meetingRequest.setStatus(status);
        meetingRequest = meetingRequestRepository.save(meetingRequest);

        return mapToResponse(meetingRequest);
    }

    @Transactional(readOnly = true)
    public List<MeetingResponse> getMeetingRequestsByRecipient(String recipientEmail, String userEmail, String authToken) {
        requireMeetingAccess(recipientEmail, userEmail, authToken);
        return meetingRequestRepository.findByRecipientEmailOrderByCreatedAtDesc(recipientEmail)
                .stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<MeetingResponse> getMeetingRequestsByRequester(String requestedBy, String userEmail, String authToken) {
        requireMeetingAccess(requestedBy, userEmail, authToken);
        return meetingRequestRepository.findByRequestedByOrderByCreatedAtDesc(requestedBy)
                .stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<MeetingResponse> getMeetingRequestsByRecommendationId(Long recommendationId, String userEmail, String authToken) {
        UserInfo user = currentUserContext.requireUser(userEmail, authToken);

        AuditRecommendation recommendation = auditRecommendationRepository.findById(recommendationId)
                .orElseThrow(() -> new ResourceNotFoundException("Recommendation not found"));

        if (!PermissionUtil.canViewRecommendation(user, recommendation)) {
            throw new BusinessRuleException("You do not have permission to view these meeting requests");
        }

        return meetingRequestRepository.findByAuditRecommendationId(recommendationId)
                .stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    public MeetingResponse respondToMeeting(Long meetingRequestId, MeetingRespondDto dto,
                                            String recipientEmail, String authToken) {
        MeetingRequest m = meetingRequestRepository.findById(meetingRequestId)
                .orElseThrow(() -> new ResourceNotFoundException("Meeting request not found"));

        if (!m.getRecipientEmail().equals(recipientEmail)) {
            throw new BusinessRuleException("You are not the recipient of this meeting request");
        }
        if (m.getStatus() != MeetingRequest.MeetingStatus.PENDING
                && m.getStatus() != MeetingRequest.MeetingStatus.RESCHEDULED) {
            throw new BusinessRuleException("This meeting request can no longer be responded to");
        }

        MeetingRequest.MeetingStatus status = parseMeetingStatus(dto.getStatus());
        if (status == null) {
            throw new BusinessRuleException("A valid status (ACCEPTED, REJECTED or RESCHEDULED) is required");
        }
        if (status == MeetingRequest.MeetingStatus.RESCHEDULED && dto.getCounterProposedDateTime() == null) {
            throw new BusinessRuleException("A proposed date and time is required when rescheduling");
        }

        m.setStatus(status);
        m.setRespondedAt(java.time.LocalDateTime.now());
        if (status == MeetingRequest.MeetingStatus.RESCHEDULED) {
            m.setCounterProposedDateTime(dto.getCounterProposedDateTime());
        } else {
            m.setCounterProposedDateTime(null);
        }
        m = meetingRequestRepository.save(m);

        try {
            notificationClient.notifyMeetingResponded(m.getRequestedBy(), m.getMeetingSubject(),
                    m.getStatus() != null ? m.getStatus().name() : "UPDATED", authToken);
        } catch (Exception ignored) {
        }
        auditLogService.log(recipientEmail, "MEETING_RESPONDED",
                "/api/meeting-requests/" + meetingRequestId + "/respond", "POST", null, null, 200,
                "Meeting '" + m.getMeetingSubject() + "' -> " + m.getStatus(), null);
        return mapToResponse(m);
    }

    public MeetingResponse requesterAction(Long meetingRequestId, RequesterMeetingActionDto dto,
                                           String requesterEmail, String authToken) {
        MeetingRequest m = meetingRequestRepository.findById(meetingRequestId)
                .orElseThrow(() -> new ResourceNotFoundException("Meeting request not found"));

        if (!m.getRequestedBy().equals(requesterEmail)) {
            throw new BusinessRuleException("You are not the requester of this meeting");
        }
        if (m.getStatus() != MeetingRequest.MeetingStatus.RESCHEDULED) {
            throw new BusinessRuleException("This meeting is not awaiting your response");
        }

        String action = dto.getStatus();
        if ("ACCEPT_RESCHEDULE".equals(action)) {
            if (m.getCounterProposedDateTime() != null) {
                m.setProposedDateTime(m.getCounterProposedDateTime());
            }
            m.setCounterProposedDateTime(null);
            m.setStatus(MeetingRequest.MeetingStatus.ACCEPTED);
        } else if ("PROPOSE_NEW_TIME".equals(action)) {
            if (dto.getProposedDateTime() == null) {
                throw new BusinessRuleException("A new proposed date and time is required");
            }
            m.setProposedDateTime(dto.getProposedDateTime());
            m.setCounterProposedDateTime(null);
            m.setStatus(MeetingRequest.MeetingStatus.PENDING);
        } else {
            throw new BusinessRuleException("Unknown action: " + action);
        }
        m = meetingRequestRepository.save(m);

        return mapToResponse(m);
    }

    private void requireMeetingAccess(String ownerEmail, String userEmail, String authToken) {
        UserInfo user = currentUserContext.requireUser(userEmail, authToken);

        if (!ownerEmail.equalsIgnoreCase(userEmail)
                && !PermissionUtil.canRequestMeetings(user)
                && !PermissionUtil.canSendReminders(user)) {
            throw new BusinessRuleException("You do not have permission to view these meeting requests");
        }
    }

    private MeetingRequest.MeetingType parseMeetingType(String type) {
        if (type == null || type.isBlank()) return MeetingRequest.MeetingType.PHYSICAL;
        try {
            return MeetingRequest.MeetingType.valueOf(type.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return MeetingRequest.MeetingType.PHYSICAL;
        }
    }

    private MeetingRequest.MeetingStatus parseMeetingStatus(String status) {
        if (status == null || status.isBlank()) return null;
        try {
            return MeetingRequest.MeetingStatus.valueOf(status.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private MeetingResponse mapToResponse(MeetingRequest meetingRequest) {
        MeetingResponse res = new MeetingResponse();
        res.setId(meetingRequest.getId());
        res.setAuditRecommendationId(meetingRequest.getAuditRecommendationId());
        res.setRecipientEmail(meetingRequest.getRecipientEmail());
        res.setRecipientName(meetingRequest.getRecipientName());
        res.setMeetingSubject(meetingRequest.getMeetingSubject());
        res.setMeetingDescription(meetingRequest.getMeetingDescription());
        res.setMeetingType(meetingRequest.getMeetingType() != null ? meetingRequest.getMeetingType().name() : null);
        res.setProposedDateTime(meetingRequest.getProposedDateTime());
        res.setRequestedBy(meetingRequest.getRequestedBy());
        res.setRequesterName(meetingRequest.getRequesterName());
        res.setStatus(meetingRequest.getStatus() != null ? meetingRequest.getStatus().name() : null);
        res.setCreatedAt(meetingRequest.getCreatedAt());
        res.setCounterProposedDateTime(meetingRequest.getCounterProposedDateTime());
        res.setRespondedAt(meetingRequest.getRespondedAt());
        return res;
    }
}