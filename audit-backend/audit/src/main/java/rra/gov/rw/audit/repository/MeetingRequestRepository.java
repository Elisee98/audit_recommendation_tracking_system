package rra.gov.rw.audit.repository;

import rra.gov.rw.audit.model.MeetingRequest;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface MeetingRequestRepository extends JpaRepository<MeetingRequest, Long> {
    List<MeetingRequest> findByAuditRecommendationId(Long auditRecommendationId);
    List<MeetingRequest> findByRecipientEmailOrderByCreatedAtDesc(String recipientEmail);
    List<MeetingRequest> findByRequestedByOrderByCreatedAtDesc(String requestedBy);
    List<MeetingRequest> findByStatus(MeetingRequest.MeetingStatus status);
}

