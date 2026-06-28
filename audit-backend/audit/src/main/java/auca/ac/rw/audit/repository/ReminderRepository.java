package auca.ac.rw.audit.repository;

import auca.ac.rw.audit.model.Reminder;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ReminderRepository extends JpaRepository<Reminder, Long> {
    List<Reminder> findByAuditRecommendationId(Long auditRecommendationId);
    List<Reminder> findByRecipientEmailOrderBySentAtDesc(String recipientEmail);
}

