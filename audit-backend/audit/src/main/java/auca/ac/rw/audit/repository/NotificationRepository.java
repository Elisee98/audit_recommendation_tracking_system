package auca.ac.rw.audit.repository;

import auca.ac.rw.audit.model.Notification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface NotificationRepository extends JpaRepository<Notification, Long> {
    List<Notification> findByRecipientEmailOrderByCreatedAtDesc(String recipientEmail);
    
    List<Notification> findByRecipientEmailAndIsReadFalseOrderByCreatedAtDesc(String recipientEmail);
    
    @Query("SELECT COUNT(n) FROM Notification n WHERE n.recipientEmail = :recipientEmail AND n.isRead = false")
    Long countUnreadByRecipientEmail(String recipientEmail);
    
    List<Notification> findByRecommendationIdOrderByCreatedAtDesc(Long recommendationId);
}

