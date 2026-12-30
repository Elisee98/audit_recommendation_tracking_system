package com.rra.audit.repository;

import java.util.List;

import com.rra.audit.model.MeetingRequest;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface MeetingRequestRepository extends JpaRepository<MeetingRequest, Long> {
    List<MeetingRequest> findByAuditRecommendationId(Long auditRecommendationId);
    List<MeetingRequest> findByRecipientEmailOrderByCreatedAtDesc(String recipientEmail);
    List<MeetingRequest> findByRequestedByOrderByCreatedAtDesc(String requestedBy);
    List<MeetingRequest> findByStatus(MeetingRequest.MeetingStatus status);
}