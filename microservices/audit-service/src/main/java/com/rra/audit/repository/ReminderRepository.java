package com.rra.audit.repository;

import java.util.List;

import com.rra.audit.model.Reminder;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface ReminderRepository extends JpaRepository<Reminder, Long> {
    List<Reminder> findByAuditRecommendationId(Long auditRecommendationId);
    List<Reminder> findByRecipientEmailOrderBySentAtDesc(String recipientEmail);
}