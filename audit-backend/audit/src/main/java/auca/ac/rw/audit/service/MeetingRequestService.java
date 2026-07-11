package auca.ac.rw.audit.service;

import auca.ac.rw.audit.dto.MeetingRequestDto;
import auca.ac.rw.audit.dto.MeetingRequestResponse;
import auca.ac.rw.audit.model.AuditRecommendation;
import auca.ac.rw.audit.model.MeetingRequest;
import auca.ac.rw.audit.model.User;
import auca.ac.rw.audit.repository.AuditRecommendationRepository;
import auca.ac.rw.audit.repository.MeetingRequestRepository;
import auca.ac.rw.audit.repository.UserRepository;
import auca.ac.rw.audit.util.PermissionUtil;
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
                    .orElseThrow(() -> new RuntimeException("Recommendation not found"));
        }
        
        // Get user and validate permissions
        User user = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new RuntimeException("User not found"));
        
        if (!PermissionUtil.canRequestMeetings(user)) {
            throw new RuntimeException("You do not have permission to request meetings");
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
                .orElseThrow(() -> new RuntimeException("Meeting request not found"));
        
        // Only recipient can update status
        if (!meetingRequest.getRecipientEmail().equals(userEmail)) {
            throw new RuntimeException("You do not have permission to update this meeting request");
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
    public List<MeetingRequestResponse> getMeetingRequestsByRecipient(String recipientEmail) {
        return meetingRequestRepository.findByRecipientEmailOrderByCreatedAtDesc(recipientEmail)
                .stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }
    
    @Transactional(readOnly = true)
    public List<MeetingRequestResponse> getMeetingRequestsByRequester(String requestedBy) {
        return meetingRequestRepository.findByRequestedByOrderByCreatedAtDesc(requestedBy)
                .stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }
    
    @Transactional(readOnly = true)
    public List<MeetingRequestResponse> getMeetingRequestsByRecommendationId(Long recommendationId) {
        return meetingRequestRepository.findByAuditRecommendationId(recommendationId)
                .stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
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
                .build();
    }
}

