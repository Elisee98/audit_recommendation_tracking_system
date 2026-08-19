package rra.gov.rw.audit.service;

import rra.gov.rw.audit.dto.MeetingRequestDto;
import rra.gov.rw.audit.dto.MeetingRequestResponse;
import rra.gov.rw.audit.dto.MeetingRespondDto;
import rra.gov.rw.audit.dto.RequesterMeetingActionDto;
import rra.gov.rw.audit.exception.BusinessRuleException;
import rra.gov.rw.audit.exception.ResourceNotFoundException;
import rra.gov.rw.audit.model.AuditRecommendation;
import rra.gov.rw.audit.model.MeetingRequest;
import rra.gov.rw.audit.model.User;
import rra.gov.rw.audit.repository.AuditRecommendationRepository;
import rra.gov.rw.audit.repository.MeetingRequestRepository;
import rra.gov.rw.audit.repository.UserRepository;
import rra.gov.rw.audit.util.PermissionUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class MeetingRequestService {
    private final MeetingRequestRepository meetingRequestRepository;
    private final AuditRecommendationRepository auditRecommendationRepository;
    private final UserRepository userRepository;
    private final EmailService emailService;
    
    @Transactional
    public MeetingRequestResponse createMeetingRequest(MeetingRequestDto request, String userEmail) {
        // Validate recommendation if provided
        if (request.getAuditRecommendationId() != null) {
            auditRecommendationRepository.findById(request.getAuditRecommendationId())
                    .orElseThrow(() -> new ResourceNotFoundException("Recommendation not found"));
        }
        
        // Get user and validate permissions
        User user = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        
        if (!PermissionUtil.canRequestMeetings(user)) {
            throw new BusinessRuleException("You do not have permission to request meetings");
        }
        
        MeetingRequest meetingRequest = new MeetingRequest();
        meetingRequest.setAuditRecommendationId(request.getAuditRecommendationId());
        meetingRequest.setRecipientEmail(request.getRecipientEmail());
        meetingRequest.setRecipientName(request.getRecipientName() != null ? request.getRecipientName() : request.getRecipientEmail());
        meetingRequest.setMeetingSubject(request.getMeetingSubject());
        meetingRequest.setMeetingDescription(request.getMeetingDescription());
        meetingRequest.setMeetingType(request.getMeetingType());
        meetingRequest.setProposedDateTime(request.getProposedDateTime());
        meetingRequest.setRequestedBy(userEmail);
        meetingRequest.setRequesterName(user.getUserId());
        meetingRequest.setStatus(MeetingRequest.MeetingStatus.PENDING);
        
        // Send email
        try {
            String proposedDt = request.getProposedDateTime() != null
                ? request.getProposedDateTime().format(java.time.format.DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm"))
                : "To be determined";
            emailService.sendMeetingRequestEmail(
                request.getRecipientEmail(),
                meetingRequest.getRecipientName(),
                user.getUserId() != null ? user.getUserId() : userEmail,
                request.getMeetingSubject(),
                request.getMeetingDescription(),
                request.getMeetingType() != null ? request.getMeetingType().name() : "PHYSICAL",
                proposedDt
            );
            meetingRequest.setEmailSent(true);
        } catch (Exception e) {
            meetingRequest.setEmailSent(false);
        }
        
        meetingRequest = meetingRequestRepository.save(meetingRequest);
        return mapToResponse(meetingRequest);
    }
    
    @Transactional
    public MeetingRequestResponse updateMeetingStatus(Long meetingRequestId, MeetingRequest.MeetingStatus status, String userEmail) {
        MeetingRequest meetingRequest = meetingRequestRepository.findById(meetingRequestId)
                .orElseThrow(() -> new ResourceNotFoundException("Meeting request not found"));
        
        // Only recipient can update status
        if (!meetingRequest.getRecipientEmail().equals(userEmail)) {
            throw new BusinessRuleException("You do not have permission to update this meeting request");
        }
        
        meetingRequest.setStatus(status);
        meetingRequest = meetingRequestRepository.save(meetingRequest);

        // Notify the requester by email
        try {
            String proposedDt = meetingRequest.getProposedDateTime() != null
                ? meetingRequest.getProposedDateTime().format(java.time.format.DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm"))
                : null;
            emailService.sendMeetingStatusUpdateEmail(
                meetingRequest.getRequestedBy(),
                meetingRequest.getRequesterName(),
                meetingRequest.getRecipientName() != null ? meetingRequest.getRecipientName() : userEmail,
                meetingRequest.getMeetingSubject(),
                status.name(),
                proposedDt
            );
        } catch (Exception ignored) {}

        return mapToResponse(meetingRequest);
    }
    
    @Transactional(readOnly = true)
    public List<MeetingRequestResponse> getMeetingRequestsByRecipient(String recipientEmail, String userEmail) {
        requireMeetingAccess(recipientEmail, userEmail);
        return meetingRequestRepository.findByRecipientEmailOrderByCreatedAtDesc(recipientEmail)
                .stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }
    
    @Transactional(readOnly = true)
    public List<MeetingRequestResponse> getMeetingRequestsByRequester(String requestedBy, String userEmail) {
        requireMeetingAccess(requestedBy, userEmail);
        return meetingRequestRepository.findByRequestedByOrderByCreatedAtDesc(requestedBy)
                .stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }
    
    @Transactional(readOnly = true)
    public List<MeetingRequestResponse> getMeetingRequestsByRecommendationId(Long recommendationId, String userEmail) {
        User user = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        AuditRecommendation recommendation = auditRecommendationRepository.findById(recommendationId)
                .orElseThrow(() -> new ResourceNotFoundException("Recommendation not found"));

        // Auditees cannot see meetings linked to a recommendation before it is dispatched.
        if (!PermissionUtil.canViewRecommendation(user, recommendation)) {
            throw new BusinessRuleException("You do not have permission to view these meeting requests");
        }

        return meetingRequestRepository.findByAuditRecommendationId(recommendationId)
                .stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    /** Only the owner of a meeting request's inbox (or auditors/directors) may read it. */
    private void requireMeetingAccess(String ownerEmail, String userEmail) {
        User user = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        if (!ownerEmail.equalsIgnoreCase(userEmail)
                && !PermissionUtil.canRequestMeetings(user)
                && !PermissionUtil.canSendReminders(user)) {
            throw new BusinessRuleException("You do not have permission to view these meeting requests");
        }
    }
    
    /**
     * Recipient responds: ACCEPTED, REJECTED, or RESCHEDULED (with a counter-proposed time).
     */
    @Transactional
    public MeetingRequestResponse respondToMeeting(Long meetingRequestId, MeetingRespondDto dto, String recipientEmail) {
        MeetingRequest m = meetingRequestRepository.findById(meetingRequestId)
                .orElseThrow(() -> new ResourceNotFoundException("Meeting request not found"));

        if (!m.getRecipientEmail().equals(recipientEmail)) {
            throw new BusinessRuleException("You are not the recipient of this meeting request");
        }
        if (m.getStatus() != MeetingRequest.MeetingStatus.PENDING &&
            m.getStatus() != MeetingRequest.MeetingStatus.RESCHEDULED) {
            throw new BusinessRuleException("This meeting request can no longer be responded to");
        }
        if (dto.getStatus() == MeetingRequest.MeetingStatus.RESCHEDULED && dto.getCounterProposedDateTime() == null) {
            throw new BusinessRuleException("A proposed date and time is required when rescheduling");
        }

        m.setStatus(dto.getStatus());
        m.setRespondedAt(java.time.LocalDateTime.now());
        if (dto.getStatus() == MeetingRequest.MeetingStatus.RESCHEDULED) {
            m.setCounterProposedDateTime(dto.getCounterProposedDateTime());
        } else {
            m.setCounterProposedDateTime(null);
        }
        m = meetingRequestRepository.save(m);

        // Email the requester
        try {
            String proposedDt = m.getProposedDateTime() != null
                ? m.getProposedDateTime().format(java.time.format.DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm"))
                : null;
            String counterDt = dto.getCounterProposedDateTime() != null
                ? dto.getCounterProposedDateTime().format(java.time.format.DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm"))
                : null;
            emailService.sendMeetingStatusUpdateEmail(
                m.getRequestedBy(),
                m.getRequesterName(),
                m.getRecipientName() != null ? m.getRecipientName() : recipientEmail,
                m.getMeetingSubject(),
                dto.getStatus().name(),
                dto.getStatus() == MeetingRequest.MeetingStatus.RESCHEDULED ? counterDt : proposedDt
            );
        } catch (Exception ignored) {}

        return mapToResponse(m);
    }

    /**
     * Requester acts on a RESCHEDULED meeting: accept the new time or propose yet another time.
     */
    @Transactional
    public MeetingRequestResponse requesterAction(Long meetingRequestId, RequesterMeetingActionDto dto, String requesterEmail) {
        MeetingRequest m = meetingRequestRepository.findById(meetingRequestId)
                .orElseThrow(() -> new ResourceNotFoundException("Meeting request not found"));

        if (!m.getRequestedBy().equals(requesterEmail)) {
            throw new BusinessRuleException("You are not the requester of this meeting");
        }
        if (m.getStatus() != MeetingRequest.MeetingStatus.RESCHEDULED) {
            throw new BusinessRuleException("This meeting is not awaiting your response");
        }

        if ("ACCEPT_RESCHEDULE".equals(dto.getAction())) {
            // Move counter-proposed time → confirmed proposed time, set ACCEPTED
            if (m.getCounterProposedDateTime() != null) {
                m.setProposedDateTime(m.getCounterProposedDateTime());
            }
            m.setCounterProposedDateTime(null);
            m.setStatus(MeetingRequest.MeetingStatus.ACCEPTED);
        } else if ("PROPOSE_NEW_TIME".equals(dto.getAction())) {
            if (dto.getNewProposedDateTime() == null) {
                throw new BusinessRuleException("A new proposed date and time is required");
            }
            m.setProposedDateTime(dto.getNewProposedDateTime());
            m.setCounterProposedDateTime(null);
            m.setStatus(MeetingRequest.MeetingStatus.PENDING);
        } else {
            throw new BusinessRuleException("Unknown action: " + dto.getAction());
        }
        m = meetingRequestRepository.save(m);

        // Email the recipient about the requester's response
        try {
            String updatedDt = m.getProposedDateTime() != null
                ? m.getProposedDateTime().format(java.time.format.DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm"))
                : null;
            if ("ACCEPT_RESCHEDULE".equals(dto.getAction())) {
                emailService.sendMeetingRequestEmail(
                    m.getRecipientEmail(),
                    m.getRecipientName(),
                    m.getRequesterName() != null ? m.getRequesterName() : requesterEmail,
                    m.getMeetingSubject(),
                    "The requester has accepted your proposed time. The meeting is confirmed.",
                    m.getMeetingType() != null ? m.getMeetingType().name() : "PHYSICAL",
                    updatedDt
                );
            } else {
                emailService.sendMeetingRequestEmail(
                    m.getRecipientEmail(),
                    m.getRecipientName(),
                    m.getRequesterName() != null ? m.getRequesterName() : requesterEmail,
                    m.getMeetingSubject(),
                    "The requester has proposed a new time for the meeting. Please review and respond.",
                    m.getMeetingType() != null ? m.getMeetingType().name() : "PHYSICAL",
                    updatedDt
                );
            }
        } catch (Exception ignored) {}

        return mapToResponse(m);
    }

    private MeetingRequestResponse mapToResponse(MeetingRequest meetingRequest) {
        return MeetingRequestResponse.builder()
                .id(meetingRequest.getId())
                .auditRecommendationId(meetingRequest.getAuditRecommendationId())
                .recipientEmail(meetingRequest.getRecipientEmail())
                .recipientName(meetingRequest.getRecipientName())
                .meetingSubject(meetingRequest.getMeetingSubject())
                .meetingDescription(meetingRequest.getMeetingDescription())
                .meetingType(meetingRequest.getMeetingType())
                .proposedDateTime(meetingRequest.getProposedDateTime())
                .requestedBy(meetingRequest.getRequestedBy())
                .requesterName(meetingRequest.getRequesterName())
                .status(meetingRequest.getStatus())
                .createdAt(meetingRequest.getCreatedAt())
                .counterProposedDateTime(meetingRequest.getCounterProposedDateTime())
                .respondedAt(meetingRequest.getRespondedAt())
                .build();
    }
}

