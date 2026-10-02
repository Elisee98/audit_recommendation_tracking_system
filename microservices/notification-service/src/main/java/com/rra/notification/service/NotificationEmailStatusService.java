package com.rra.notification.service;

import com.rra.notification.model.EmailDeliveryStatus;
import com.rra.notification.repository.NotificationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotificationEmailStatusService {

    private final NotificationRepository repository;

    public NotificationEmailStatusService(NotificationRepository repository) {
        this.repository = repository;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(Long notificationId, EmailDeliveryStatus status) {
        if (notificationId == null || status == null) return;
        repository.findById(notificationId).ifPresent(notification -> {
            notification.setEmailDeliveryStatus(status);
            notification.setEmailSent(status == EmailDeliveryStatus.SENT);
            repository.save(notification);
        });
    }
}
