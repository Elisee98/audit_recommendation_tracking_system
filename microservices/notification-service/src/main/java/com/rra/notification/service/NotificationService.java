package com.rra.notification.service;

import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

import com.rra.notification.dto.NotificationRequest;
import com.rra.notification.dto.NotificationResponse;
import com.rra.notification.model.Notification;
import com.rra.notification.model.EmailDeliveryStatus;
import com.rra.notification.repository.NotificationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class NotificationService {

    private final NotificationRepository repository;
    private final EmailService emailService;
    private final NotificationEmailStatusService emailStatusService;

    public NotificationService(NotificationRepository repository, EmailService emailService,
                               NotificationEmailStatusService emailStatusService) {
        this.repository = repository;
        this.emailService = emailService;
        this.emailStatusService = emailStatusService;
    }

    public NotificationResponse create(NotificationRequest req) {
        Notification n = new Notification();
        n.setRecipientEmail(normalizeEmail(req.getRecipientEmail()));
        n.setSubject(req.getSubject());
        n.setTitle(req.getTitle() == null || req.getTitle().isBlank() ? req.getSubject() : req.getTitle());
        n.setRecipientName(req.getRecipientName());
        n.setRecipientRole(req.getRecipientRole());
        n.setMessage(req.getMessage());
        if (req.getType() != null) n.setType(req.getType());
        n.setRecommendationId(req.getRecommendationId());
        n.setRecommendationNumber(req.getRecommendationNumber());
        n.setEvidenceId(req.getEvidenceId());
        n.setFileName(req.getFileName());
        n.setEmailDeliveryStatus(EmailDeliveryStatus.SKIPPED);

        Notification saved = repository.save(n);
        emailService.sendAsync(n.getRecipientEmail(), n.getTitle(), req.getMessage())
            .whenComplete((status, error) -> emailStatusService.record(saved.getId(),
                error == null && status != null ? status : EmailDeliveryStatus.FAILED));
        return toResponse(saved);
    }

    public List<NotificationResponse> findByRecipient(String email) {
        return repository.findByRecipientEmailIgnoreCaseOrderByCreatedAtDesc(email).stream()
                .map(this::toResponse).collect(Collectors.toList());
    }

    public List<NotificationResponse> findUnread(String email) {
        return repository.findByRecipientEmailIgnoreCaseAndIsReadFalseOrderByCreatedAtDesc(email).stream()
                .map(this::toResponse).collect(Collectors.toList());
    }

    public long countUnread(String email) {
        return repository.countByRecipientEmailIgnoreCaseAndIsReadFalse(email);
    }

    public void markAllRead(String email) {
        repository.findByRecipientEmailIgnoreCaseAndIsReadFalseOrderByCreatedAtDesc(email)
                .forEach(notification -> notification.setIsRead(true));
    }

    public NotificationResponse findById(Long id) {
        Notification n = repository.findById(id)
                .orElseThrow(() -> new RuntimeException("Notification not found: " + id));
        return toResponse(n);
    }

    public NotificationResponse markRead(Long id) {
        Notification n = repository.findById(id)
                .orElseThrow(() -> new RuntimeException("Notification not found: " + id));
        n.setIsRead(true);
        return toResponse(repository.save(n));
    }

    public void softDelete(Long id) {
        Notification n = repository.findById(id)
                .orElseThrow(() -> new RuntimeException("Notification not found: " + id));
        n.setIsDeleted(true);
        repository.save(n);
    }

    private NotificationResponse toResponse(Notification n) {
        NotificationResponse res = new NotificationResponse();
        res.setId(n.getId());
        res.setRecipientEmail(n.getRecipientEmail());
        res.setSubject(n.getSubject());
        res.setTitle(n.getTitle());
        res.setRecipientName(n.getRecipientName());
        res.setRecipientRole(n.getRecipientRole());
        res.setMessage(n.getMessage());
        res.setType(n.getType());
        res.setRecommendationId(n.getRecommendationId());
        res.setRecommendationNumber(n.getRecommendationNumber());
        res.setEvidenceId(n.getEvidenceId());
        res.setFileName(n.getFileName());
        res.setEmailDeliveryStatus(n.getEmailDeliveryStatus() != null ? n.getEmailDeliveryStatus().name() : null);
        res.setEmailSent(n.getEmailSent());
        res.setIsRead(n.getIsRead());
        res.setCreatedAt(n.getCreatedAt() != null ? n.getCreatedAt().toString() : null);
        return res;
    }

    private static String normalizeEmail(String email) {
        return email == null ? null : email.trim().toLowerCase(Locale.ROOT);
    }
}
