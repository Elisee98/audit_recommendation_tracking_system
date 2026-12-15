package com.rra.notification.repository;

import java.util.List;

import com.rra.notification.model.Notification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface NotificationRepository extends JpaRepository<Notification, Long> {

    List<Notification> findByRecipientEmailIgnoreCaseOrderByCreatedAtDesc(String email);

    List<Notification> findByRecipientEmailIgnoreCaseAndIsReadFalseOrderByCreatedAtDesc(String email);

    long countByRecipientEmailIgnoreCaseAndIsReadFalse(String email);
}
