package com.rra.audit.service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

import com.rra.audit.dto.ReminderRequest;
import com.rra.audit.dto.ReminderResponse;
import com.rra.audit.exception.BusinessRuleException;
import com.rra.audit.exception.ResourceNotFoundException;
import com.rra.audit.model.AuditRecommendation;
import com.rra.audit.model.Reminder;
import com.rra.audit.model.UserInfo;
import com.rra.audit.repository.AuditRecommendationRepository;
import com.rra.audit.repository.ReminderRepository;
import com.rra.audit.util.PermissionUtil;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class ReminderService {

    private final ReminderRepository reminderRepository;
    private final AuditRecommendationRepository auditRecommendationRepository;
    private final CurrentUserContext currentUserContext;

    public ReminderService(ReminderRepository reminderRepository,
                           AuditRecommendationRepository auditRecommendationRepository,
                           CurrentUserContext currentUserContext) {
        this.reminderRepository = reminderRepository;
        this.auditRecommendationRepository = auditRecommendationRepository;
        this.currentUserContext = currentUserContext;
    }

    public ReminderResponse sendReminder(Long recommendationId, ReminderRequest request,
                                         String userEmail, String authToken) {
        AuditRecommendation recommendation = auditRecommendationRepository.findById(recommendationId)
                .orElseThrow(() -> new ResourceNotFoundException("Recommendation not found"));

        UserInfo user = currentUserContext.requireUser(userEmail, authToken);

        if (!PermissionUtil.canSendReminders(user)) {
            throw new BusinessRuleException("You do not have permission to send reminders");
        }

        Reminder reminder = new Reminder();
        reminder.setAuditRecommendationId(recommendationId);
        reminder.setRecipientEmail(request.getRecipientEmail());
        reminder.setRecipientName(request.getRecipientEmail());
        reminder.setReminderMessage(request.getMessage());
        reminder.setSentBy(user.getEmail());
        reminder.setSenderName(user.getUserId());
        reminder.setSentAt(LocalDateTime.now());
        reminder.setEmailSent(false);

        return mapToResponse(reminderRepository.save(reminder));
    }

    @Transactional(readOnly = true)
    public List<ReminderResponse> getRemindersByRecommendationId(Long recommendationId, String userEmail, String authToken) {
        UserInfo user = currentUserContext.requireUser(userEmail, authToken);

        AuditRecommendation recommendation = auditRecommendationRepository.findById(recommendationId)
                .orElseThrow(() -> new ResourceNotFoundException("Recommendation not found"));

        if (!PermissionUtil.canViewRecommendation(user, recommendation)) {
            throw new BusinessRuleException("You do not have permission to view these reminders");
        }

        return reminderRepository.findByAuditRecommendationId(recommendationId)
                .stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<ReminderResponse> getRemindersByRecipient(String recipientEmail, String userEmail, String authToken) {
        UserInfo user = currentUserContext.requireUser(userEmail, authToken);

        if (!recipientEmail.equalsIgnoreCase(userEmail) && !PermissionUtil.canSendReminders(user)) {
            throw new BusinessRuleException("You do not have permission to view these reminders");
        }

        return reminderRepository.findByRecipientEmailOrderBySentAtDesc(recipientEmail)
                .stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    private ReminderResponse mapToResponse(Reminder reminder) {
        ReminderResponse res = new ReminderResponse();
        res.setId(reminder.getId());
        res.setAuditRecommendationId(reminder.getAuditRecommendationId());
        res.setRecipientEmail(reminder.getRecipientEmail());
        res.setRecipientName(reminder.getRecipientName());
        res.setReminderMessage(reminder.getReminderMessage());
        res.setSentBy(reminder.getSentBy());
        res.setSenderName(reminder.getSenderName());
        res.setSentAt(reminder.getSentAt());
        res.setEmailSent(reminder.getEmailSent());
        return res;
    }
}