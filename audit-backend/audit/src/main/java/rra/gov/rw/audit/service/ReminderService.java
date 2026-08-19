package rra.gov.rw.audit.service;

import rra.gov.rw.audit.dto.ReminderRequest;
import rra.gov.rw.audit.exception.BusinessRuleException;
import rra.gov.rw.audit.exception.ResourceNotFoundException;
import rra.gov.rw.audit.model.AuditRecommendation;
import rra.gov.rw.audit.model.Reminder;
import rra.gov.rw.audit.model.User;
import rra.gov.rw.audit.repository.AuditRecommendationRepository;
import rra.gov.rw.audit.repository.ReminderRepository;
import rra.gov.rw.audit.repository.UserRepository;
import rra.gov.rw.audit.util.PermissionUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ReminderService {
    private final ReminderRepository reminderRepository;
    private final AuditRecommendationRepository auditRecommendationRepository;
    private final UserRepository userRepository;
    private final EmailService emailService;
    
    @Transactional
    public Reminder sendReminder(Long recommendationId, ReminderRequest request, String userEmail) {
        // Validate recommendation exists
        AuditRecommendation recommendation = auditRecommendationRepository.findById(recommendationId)
                .orElseThrow(() -> new ResourceNotFoundException("Recommendation not found"));
        
        // Get user and validate permissions
        User user = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        
        if (!PermissionUtil.canSendReminders(user)) {
            throw new BusinessRuleException("You do not have permission to send reminders");
        }
        
        Reminder reminder = new Reminder();
        reminder.setAuditRecommendationId(recommendationId);
        reminder.setRecipientEmail(request.getRecipientEmail());
        reminder.setRecipientName(request.getRecipientName() != null ? request.getRecipientName() : request.getRecipientEmail());
        reminder.setReminderMessage(request.getReminderMessage());
        reminder.setSentBy(userEmail);
        reminder.setSenderName(user.getUserId());
        reminder.setSentAt(LocalDateTime.now());
        
        // Send email
        try {
            String subject = "Reminder: Audit Recommendation - " + recommendation.getRecommendationNumber();
            emailService.sendEmail(request.getRecipientEmail(), subject, request.getReminderMessage());
            reminder.setEmailSent(true);
        } catch (Exception e) {
            reminder.setEmailSent(false);
        }
        
        return reminderRepository.save(reminder);
    }
    
    @Transactional(readOnly = true)
    public List<Reminder> getRemindersByRecommendationId(Long recommendationId, String userEmail) {
        // Get user and validate permissions
        User user = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        AuditRecommendation recommendation = auditRecommendationRepository.findById(recommendationId)
                .orElseThrow(() -> new ResourceNotFoundException("Recommendation not found"));

        // Auditees cannot view reminders for a recommendation before it is dispatched.
        if (!PermissionUtil.canViewRecommendation(user, recommendation)) {
            throw new BusinessRuleException("You do not have permission to view these reminders");
        }

        return reminderRepository.findByAuditRecommendationId(recommendationId);
    }
    
    @Transactional(readOnly = true)
    public List<Reminder> getRemindersByRecipient(String recipientEmail, String userEmail) {
        User user = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        // Only the recipient (or auditors/directors) may view a recipient's reminders.
        if (!recipientEmail.equalsIgnoreCase(userEmail) && !PermissionUtil.canSendReminders(user)) {
            throw new BusinessRuleException("You do not have permission to view these reminders");
        }

        return reminderRepository.findByRecipientEmailOrderBySentAtDesc(recipientEmail);
    }
}

