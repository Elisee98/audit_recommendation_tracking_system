package rra.gov.rw.audit.service;

import rra.gov.rw.audit.exception.ResourceNotFoundException;
import rra.gov.rw.audit.dto.NotificationResponse;
import rra.gov.rw.audit.model.AuditRecommendation;
import rra.gov.rw.audit.model.Evidence;
import rra.gov.rw.audit.model.Notification;
import rra.gov.rw.audit.model.NotificationType;
import rra.gov.rw.audit.model.Role;
import rra.gov.rw.audit.model.User;
import rra.gov.rw.audit.repository.NotificationRepository;
import rra.gov.rw.audit.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class NotificationService {
    private final NotificationRepository notificationRepository;
    private final EmailService emailService;
    private final UserRepository userRepository;

    /** Recipients on these domains are treated as non-real mailboxes: they get the in-app bell only, no email. */
    @org.springframework.beans.factory.annotation.Value("${app.mail.skip-domains:rra.gov.rw,example.com,example.org,example.net,test,localhost,invalid,local}")
    private String skipEmailDomainsCsv;

    @Transactional
    public void notifyRecommendationUploaded(AuditRecommendation recommendation) {
        String title = "New Audit Recommendation for Your Department";
        String message = String.format(
            "A new audit recommendation has been raised for your department:\n\n" +
            "Recommendation Number: %s\n" +
            "Finding Title: %s\n" +
            "Responsible Department: %s\n" +
            "Audit Type: %s\n\n" +
            "Please log in to the Audit Recommendation Tracking System (ARTS) to review the details.",
            recommendation.getRecommendationNumber(),
            recommendation.getFindingTitle(),
            recommendation.getResponsibleDepartment() != null ? recommendation.getResponsibleDepartment() : "Not specified",
            recommendation.getAuditType()
        );

        // Notify ALL registered users in the responsible department
        notifyDepartmentUsers(recommendation, title, message, NotificationType.RECOMMENDATION_UPLOADED);

        // Notify management (auditor in charge, QMS Team Leader, Director, Assistant to Commissioner, Commissioner)
        notifyManagement(title, message, NotificationType.RECOMMENDATION_UPLOADED, recommendation);
    }

    @Transactional
    public void notifyRecommendationSubmitted(AuditRecommendation recommendation) {
        String title = "Audit Recommendation Submitted for Validation";
        String message = String.format(
            "An audit recommendation has been submitted for validation:\n\n" +
            "Recommendation Number: %s\n" +
            "Finding Title: %s\n" +
            "Responsible Department: %s\n" +
            "Submitted by: %s",
            recommendation.getRecommendationNumber(),
            recommendation.getFindingTitle(),
            recommendation.getResponsibleDepartment() != null ? recommendation.getResponsibleDepartment() : "Not specified",
            recommendation.getAssignedFocalPerson() != null ? recommendation.getAssignedFocalPerson() : "Unknown"
        );

        // Notify validation auditor
        if (recommendation.getValidationAuditor() != null && !recommendation.getValidationAuditor().isEmpty()) {
            createAndSendNotification(
                recommendation.getValidationAuditor(),
                "Auditor",
                "Auditor",
                title,
                message,
                NotificationType.RECOMMENDATION_SUBMITTED,
                recommendation
            );
        }

        // Notify management
        notifyManagement(title, message, NotificationType.RECOMMENDATION_SUBMITTED, recommendation);
    }

    @Transactional
    public void notifyRecommendationUpdated(AuditRecommendation recommendation) {
        String title = "Audit Recommendation Updated - Action Required";
        String message = String.format(
            "An audit recommendation for your department has been updated:\n\n" +
            "Recommendation Number: %s\n" +
            "Finding Title: %s\n" +
            "Responsible Department: %s\n" +
            "Current Status: %s\n\n" +
            "Please log in to the Audit Recommendation Tracking System (ARTS) to review the changes.",
            recommendation.getRecommendationNumber(),
            recommendation.getFindingTitle(),
            recommendation.getResponsibleDepartment() != null ? recommendation.getResponsibleDepartment() : "Not specified",
            recommendation.getWorkflowStatus() != null ? recommendation.getWorkflowStatus().toString().replace("_", " ") : "Unknown"
        );

        // Notify ALL registered users in the responsible department
        notifyDepartmentUsers(recommendation, title, message, NotificationType.RECOMMENDATION_UPDATED);

        // Notify management
        notifyManagement(title, message, NotificationType.RECOMMENDATION_UPDATED, recommendation);
    }

    @Transactional
    public void notifyRecommendationReturnedToAuditor(AuditRecommendation recommendation) {
        String title = "Audit Recommendation Returned — Action Required";
        String message = String.format(
            "A recommendation has been returned to the audit team for revision:\n\n" +
            "Recommendation Number: %s\n" +
            "Finding Title: %s\n" +
            "Responsible Department: %s\n" +
            "Reason: %s\n\n" +
            "Please review the feedback in ARTS and resubmit after making the necessary changes.",
            recommendation.getRecommendationNumber(),
            recommendation.getFindingTitle(),
            recommendation.getResponsibleDepartment() != null ? recommendation.getResponsibleDepartment() : "Not specified",
            recommendation.getDirectorComment() != null ? recommendation.getDirectorComment() : "No reason provided"
        );

        if (recommendation.getUploadedBy() != null && recommendation.getUploadedBy().getEmail() != null) {
            createAndSendNotification(
                recommendation.getUploadedBy().getEmail(),
                recommendation.getUploadedBy().getUserId(),
                "Auditor",
                title,
                message,
                NotificationType.RECOMMENDATION_UPDATED,
                recommendation
            );
        }

        notifyManagement(title, message, NotificationType.RECOMMENDATION_UPDATED, recommendation);
    }

    @Transactional
    public void notifyRecommendationValidated(AuditRecommendation recommendation) {
        notifyRecommendationValidated(recommendation, null);
    }

    @Transactional
    public void notifyRecommendationValidated(AuditRecommendation recommendation, String actingUserEmail) {
        String validationStatusLabel = recommendation.getValidationStatus() != null
            ? recommendation.getValidationStatus().toString().replace("_", " ") : "Unknown";

        String title = "Audit Recommendation Validated by Director";
        String message = String.format(
            "An audit recommendation has been validated by the Director/Team Leader QMS:\n\n" +
            "Recommendation Number: %s\n" +
            "Finding Title: %s\n" +
            "Responsible Department: %s\n" +
            "Validation Status: %s\n\n" +
            "Please review the updated status in the Audit Recommendation Tracking System.",
            recommendation.getRecommendationNumber(),
            recommendation.getFindingTitle(),
            recommendation.getResponsibleDepartment() != null ? recommendation.getResponsibleDepartment() : "Not specified",
            validationStatusLabel
        );

        // 1. Notify the audit team member who uploaded the recommendation
        if (recommendation.getUploadedBy() != null && recommendation.getUploadedBy().getEmail() != null) {
            createAndSendNotification(
                recommendation.getUploadedBy().getEmail(),
                recommendation.getUploadedBy().getUserId(),
                "Internal Auditor",
                title,
                message,
                NotificationType.RECOMMENDATION_VALIDATED,
                recommendation
            );
        }

        // 2. Notify ALL registered users in the responsible department
        notifyDepartmentUsers(recommendation, title, message, NotificationType.RECOMMENDATION_VALIDATED, actingUserEmail);

        // 3. Notify management (excluding the director who performed the validation)
        notifyManagement(title, message, NotificationType.RECOMMENDATION_VALIDATED, recommendation, actingUserEmail);
    }

    /**
     * Department submitted evidence before a formal recommendation exists.
     *
     * @param track  "IA" to notify Internal Audit team only; "QMS" to notify QMS team only;
     *               null/blank to notify all audit roles (backward-compatible default).
     */
    @Transactional
    public void notifyAuditorsOfStandaloneDepartmentEvidence(Evidence evidence, String departmentName, String uploadedByEmail, String track) {
        String trackLabel = "QMS".equalsIgnoreCase(track != null ? track.trim() : "") ? "QMS" : "Internal Audit";
        String title = "Department evidence submitted (awaiting recommendation) - " + trackLabel;
        String message = String.format(
                "A department has submitted evidence that is not yet linked to a formal audit recommendation:\n\n" +
                "Track: %s\n" +
                "Department: %s\n" +
                "Uploaded by: %s\n" +
                "Implementation activities: %s\n" +
                "Person who carried out the finding: %s\n" +
                "Detail description: %s\n" +
                "Evidence file: %s\n" +
                "Evidence ID: %d\n\n" +
                "Review in ARTS. You may create a recommendation with or without linking this evidence.",
                trackLabel,
                departmentName != null ? departmentName : "-",
                uploadedByEmail != null ? uploadedByEmail : "Unknown",
                evidence.getImplementationActivities() != null ? evidence.getImplementationActivities() : "-",
                evidence.getPersonCarriedOut() != null ? evidence.getPersonCarriedOut() : "-",
                evidence.getDescription() != null ? evidence.getDescription() : "-",
                evidence.getFileName() != null ? evidence.getFileName() : "(no file - text-only submission)",
                evidence.getId()
        );
        notifyAuditorsAndManagementStandalone(title, message, evidence.getId(), track);
    }

    private void notifyAuditorsAndManagementStandalone(String title, String message, Long evidenceId, String track) {
        List<Role> targetRoles;
        if ("QMS".equalsIgnoreCase(track != null ? track.trim() : "")) {
            targetRoles = Arrays.asList(Role.QMS_AUDITOR, Role.TEAM_LEADER_QMS);
        } else if ("IA".equalsIgnoreCase(track != null ? track.trim() : "")) {
            targetRoles = Arrays.asList(Role.INTERNAL_AUDITOR, Role.DIRECTOR_IA);
        } else {
            // No track specified -- notify all audit management roles (backward-compatible)
            targetRoles = Arrays.asList(
                    Role.INTERNAL_AUDITOR,
                    Role.QMS_AUDITOR,
                    Role.DIRECTOR_IA,
                    Role.TEAM_LEADER_QMS
            );
        }
        for (Role role : targetRoles) {
            List<User> usersWithRole = userRepository.findByRole(role);
            for (User user : usersWithRole) {
                if (user.getEmail() == null) continue;
                createStandaloneNotification(user, title, message, evidenceId);
            }
        }
    }

    private void createStandaloneNotification(User user, String title, String message, Long evidenceId) {
        Notification notification = new Notification();
        notification.setRecipientEmail(user.getEmail());
        notification.setRecipientName(user.getUserId() != null ? user.getUserId() : user.getEmail());
        notification.setRecipientRole(user.getRole() != null ? user.getRole().name() : "");
        notification.setTitle(title);
        notification.setMessage(message);
        notification.setNotificationType(NotificationType.STANDALONE_EVIDENCE_SUBMITTED);
        notification.setRecommendationId(null);
        notification.setRecommendationNumber(null);
        notification.setEvidenceId(evidenceId);
        notification.setIsRead(false);
        notification = notificationRepository.save(notification);
        if (isEmailDeliverable(user.getEmail())) {
            try {
                emailService.sendNotificationEmail(user.getEmail(), notification.getRecipientName(), title, message);
                notification.setEmailSent(true);
                notificationRepository.save(notification);
            } catch (Exception e) {
                log.error("Failed to send email for standalone evidence notification: {}", user.getEmail(), e);
            }
        } else {
            log.info("Bell-only standalone-evidence notification (email skipped): {}", user.getEmail());
        }
    }

    /** A "real" address is well-formed and not on a configured placeholder/test domain. */
    private boolean isEmailDeliverable(String email) {
        if (email == null) return false;
        String e = email.trim().toLowerCase();
        if (!e.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) return false;
        String domain = e.substring(e.indexOf('@') + 1);
        for (String skip : skipEmailDomainsCsv.split(",")) {
            String s = skip.trim().toLowerCase();
            if (!s.isEmpty() && (domain.equals(s) || domain.endsWith("." + s))) return false;
        }
        return true;
    }

    @Transactional
    public void notifyDirectorOfValidatedResponse(AuditRecommendation recommendation) {
        String title = "Department Response Validated - Director Review Required";
        String message = String.format(
            "A department response has been validated by the auditor and requires your review:\n\n" +
            "Recommendation Number: %s\n" +
            "Finding Title: %s\n" +
            "Department: %s\n\n" +
            "Please review and provide final validation.",
            recommendation.getRecommendationNumber(),
            recommendation.getFindingTitle(),
            recommendation.getResponsibleDepartment()
        );

        // Notify the responsible director for this recommendation's track
        List<Role> directorRoles = Arrays.asList(
            directorRoleFor(recommendation)
        );

        for (Role role : directorRoles) {
            List<User> directors = userRepository.findByRole(role);
            for (User director : directors) {
                if (director.getEmail() != null) {
                    createAndSendNotification(
                        director.getEmail(),
                        director.getUserId(),
                        role.name(),
                        title,
                        message,
                        NotificationType.RECOMMENDATION_VALIDATED,
                        recommendation
                    );
                }
            }
        }
    }

    @Transactional
    public void notifyDepartmentOfReturn(AuditRecommendation recommendation, String returnComment) {
        String title = "Response Returned - Revision Required";
        String message = String.format(
            "Your response has been returned for revision:\n\n" +
            "Recommendation Number: %s\n" +
            "Finding Title: %s\n" +
            "Comment: %s\n\n" +
            "Please revise and resubmit your response.",
            recommendation.getRecommendationNumber(),
            recommendation.getFindingTitle(),
            returnComment != null ? returnComment : "No comment provided"
        );

        // Notify department users
        notifyDepartmentUsers(recommendation, title, message, NotificationType.RECOMMENDATION_UPDATED);
    }

    /** Director role that owns a recommendation's track. */
    private Role directorRoleFor(AuditRecommendation rec) {
        AuditRecommendation.RecommendationType t = rec.getRecommendationType();
        if (t == AuditRecommendation.RecommendationType.QMS_IA || t == AuditRecommendation.RecommendationType.QMS_EA) {
            return Role.TEAM_LEADER_QMS;
        }
        return Role.DIRECTOR_IA;
    }

    /** Notify the responsible director(s) that a new recommendation awaits dispatch (auditor -> director). */
    @Transactional
    public void notifyDirectorsOfNewRecommendation(AuditRecommendation recommendation) {
        String title = "New Recommendation Awaiting Dispatch";
        String message = String.format(
            "A new audit recommendation has been submitted and is awaiting your dispatch to the responsible department:\n\n" +
            "Recommendation Number: %s\n" +
            "Finding Title: %s\n" +
            "Type: %s\n" +
            "Responsible Department: %s\n\n" +
            "Please review and dispatch it in ARTS.",
            recommendation.getRecommendationNumber(),
            recommendation.getFindingTitle(),
            recommendation.getRecommendationType() != null ? recommendation.getRecommendationType().name() : "-",
            recommendation.getResponsibleDepartment() != null ? recommendation.getResponsibleDepartment() : "Not specified"
        );

        List<Role> roles = Arrays.asList(directorRoleFor(recommendation));
        for (Role role : roles) {
            for (User director : userRepository.findByRole(role)) {
                if (director.getEmail() != null) {
                    createAndSendNotification(
                        director.getEmail(),
                        director.getUserId() != null ? director.getUserId() : director.getEmail(),
                        role.name(),
                        title, message,
                        NotificationType.RECOMMENDATION_UPLOADED,
                        recommendation
                    );
                }
            }
        }
    }

    /** Department is notified (and gains visibility) only after the director dispatches. */
    @Transactional
    public void notifyDepartmentOfDispatch(AuditRecommendation recommendation) {
        String title = "New Audit Recommendation Assigned to Your Department";
        String message = String.format(
            "A recommendation has been dispatched to your department for response and evidence:\n\n" +
            "Recommendation Number: %s\n" +
            "Finding Title: %s\n" +
            "Responsible Department: %s\n\n" +
            "Please log in to ARTS to respond and submit evidence.",
            recommendation.getRecommendationNumber(),
            recommendation.getFindingTitle(),
            recommendation.getResponsibleDepartment() != null ? recommendation.getResponsibleDepartment() : "Not specified"
        );
        notifyDepartmentUsers(recommendation, title, message, NotificationType.RECOMMENDATION_UPLOADED);
    }

    /**
     * Notifies every registered user who belongs to the recommendation's responsible department.
     * Skips the uploader (audit team) so they don't receive a duplicate.
     */
    private void notifyDepartmentUsers(
            AuditRecommendation recommendation,
            String title,
            String message,
            NotificationType type) {
        notifyDepartmentUsers(recommendation, title, message, type, null);
    }

    private void notifyDepartmentUsers(
            AuditRecommendation recommendation,
            String title,
            String message,
            NotificationType type,
            String excludeEmail) {

        String dept = recommendation.getResponsibleDepartment();
        if (dept == null || dept.isBlank()) return;

        String uploaderEmail = (recommendation.getUploadedBy() != null)
            ? recommendation.getUploadedBy().getEmail() : null;

        List<User> deptUsers = userRepository.findByDepartment(dept);
        for (User user : deptUsers) {
            if (user.getEmail() != null && user.getEmail().equals(uploaderEmail)) continue;
            if (excludeEmail != null && user.getEmail() != null && user.getEmail().equals(excludeEmail)) continue;
            if (user.getRole() == Role.DIRECTOR_IA
                    || user.getRole() == Role.TEAM_LEADER_QMS
                    || user.getRole() == Role.INTERNAL_AUDITOR
                    || user.getRole() == Role.QMS_AUDITOR) continue;
            createAndSendNotification(
                user.getEmail(),
                user.getUserId() != null ? user.getUserId() : user.getEmail(),
                user.getRole() != null ? user.getRole().name() : "DEPARTMENTAL_STAFF",
                title, message, type, recommendation
            );
        }
    }

    private void notifyManagement(String title, String message, NotificationType type, AuditRecommendation recommendation) {
        notifyManagement(title, message, type, recommendation, null);
    }

    private void notifyManagement(String title, String message, NotificationType type, AuditRecommendation recommendation, String excludeEmail) {
        String uploaderEmail = (recommendation.getUploadedBy() != null)
            ? recommendation.getUploadedBy().getEmail() : null;

        List<Role> managementRoles = Arrays.asList(
            Role.INTERNAL_AUDITOR, Role.QMS_AUDITOR, Role.DIRECTOR_IA, Role.TEAM_LEADER_QMS
        );

        for (Role role : managementRoles) {
            List<User> usersWithRole = userRepository.findByRole(role);
            for (User user : usersWithRole) {
                if (user.getEmail() == null) continue;
                if (user.getEmail().equals(uploaderEmail)) continue;
                if (excludeEmail != null && user.getEmail().equals(excludeEmail)) continue;
                createAndSendNotification(
                    user.getEmail(),
                    user.getUserId() != null ? user.getUserId() : user.getEmail(),
                    role.name(), title, message, type, recommendation
                );
            }
        }
    }

    private void createAndSendNotification(
            String recipientEmail,
            String recipientName,
            String recipientRole,
            String title,
            String message,
            NotificationType type,
            AuditRecommendation recommendation) {

        Notification notification = new Notification();
        notification.setRecipientEmail(recipientEmail);
        notification.setRecipientName(recipientName);
        notification.setRecipientRole(recipientRole);
        notification.setTitle(title);
        notification.setMessage(message);
        notification.setNotificationType(type);
        notification.setRecommendationId(recommendation.getId());
        notification.setRecommendationNumber(recommendation.getRecommendationNumber());
        notification.setIsRead(false);
        notification = notificationRepository.save(notification);
        if (isEmailDeliverable(recipientEmail)) {
            try {
                emailService.sendNotificationEmail(recipientEmail, recipientName, title, message);
                notification.setEmailSent(true);
                notificationRepository.save(notification);
            } catch (Exception e) {
                log.error("Failed to send email notification to: {}", recipientEmail, e);
            }
        } else {
            log.info("Bell-only notification (email skipped for non-real address): {}", recipientEmail);
        }
    }

    @Transactional
    public void notifyAuditorOfDepartmentResponse(AuditRecommendation recommendation, rra.gov.rw.audit.model.DepartmentResponse response) {
        String title = "Department Response Submitted for Validation";
        String message = String.format(
            "A department has submitted their response for validation:\n\n" +
            "Recommendation Number: %s\n" +
            "Finding Title: %s\n" +
            "Department: %s\n" +
            "Submitted by: %s\n\n" +
            "Please review and validate the response.",
            recommendation.getRecommendationNumber(),
            recommendation.getFindingTitle(),
            recommendation.getResponsibleDepartment(),
            response.getSubmittedBy() != null ? response.getSubmittedBy().getEmail() : "Unknown"
        );
        if (recommendation.getUploadedBy() != null && recommendation.getUploadedBy().getEmail() != null) {
            createAndSendNotification(
                    recommendation.getUploadedBy().getEmail(),
                    recommendation.getUploadedBy().getUserId() != null ? recommendation.getUploadedBy().getUserId() : recommendation.getUploadedBy().getEmail(),
                    "Internal Auditor", title, message, NotificationType.RECOMMENDATION_SUBMITTED, recommendation
            );
        }
    }

    /** Director is notified directly on department submission — parallel validation (director wins). */
    @Transactional
    public void notifyDirectorOfSubmission(AuditRecommendation recommendation) {
        String title = "Department Response Submitted - Director Validation Required";
        String message = String.format(
            "A department has submitted their response and it now awaits YOUR final validation:\n\n" +
            "Recommendation Number: %s\n" +
            "Finding Title: %s\n" +
            "Department: %s\n\n" +
            "Please review and provide the final validation (your verdict is final).",
            recommendation.getRecommendationNumber(),
            recommendation.getFindingTitle(),
            recommendation.getResponsibleDepartment() != null ? recommendation.getResponsibleDepartment() : "Not specified"
        );
        List<Role> directorRoles = Arrays.asList(directorRoleFor(recommendation));
        for (Role role : directorRoles) {
            for (User director : userRepository.findByRole(role)) {
                if (director.getEmail() != null) {
                    createAndSendNotification(
                        director.getEmail(),
                        director.getUserId() != null ? director.getUserId() : director.getEmail(),
                        role.name(),
                        title, message, NotificationType.RECOMMENDATION_SUBMITTED, recommendation
                    );
                }
            }
        }
    }

    /** Director is notified once the auditor has validated — final call still on the director. */
    @Transactional
    public void notifyDirectorOfAuditorValidation(AuditRecommendation recommendation) {
        String title = "Auditor Validated - Director Final Validation Required";
        String message = String.format(
            "The auditor has validated a department response for your recommendation.\n" +
            "Your final validation is still required (director's verdict is final):\n\n" +
            "Recommendation Number: %s\n" +
            "Finding Title: %s\n" +
            "Department: %s\n\n" +
            "Please review the auditor's verdict and give the final validation in ARTS.",
            recommendation.getRecommendationNumber(),
            recommendation.getFindingTitle(),
            recommendation.getResponsibleDepartment() != null ? recommendation.getResponsibleDepartment() : "Not specified"
        );
        List<Role> directorRoles = Arrays.asList(directorRoleFor(recommendation));
        for (Role role : directorRoles) {
            for (User director : userRepository.findByRole(role)) {
                if (director.getEmail() != null) {
                    createAndSendNotification(
                        director.getEmail(),
                        director.getUserId() != null ? director.getUserId() : director.getEmail(),
                        role.name(),
                        title, message, NotificationType.RECOMMENDATION_VALIDATED, recommendation
                    );
                }
            }
        }
    }

    @Transactional
    public void notifyAuditorsOfEvidenceUploaded(AuditRecommendation recommendation, String departmentUserEmail) {
        String title = "Evidence Uploaded by Department";
        String message = String.format(
                "A department user has uploaded evidence for the following recommendation:\n\n" +
                "Recommendation Number: %s\n" +
                "Finding Title: %s\n" +
                "Department: %s\n" +
                "Uploaded by: %s\n\n" +
                "Please review in ARTS.",
                recommendation.getRecommendationNumber(),
                recommendation.getFindingTitle(),
                recommendation.getResponsibleDepartment() != null ? recommendation.getResponsibleDepartment() : "-",
                departmentUserEmail != null ? departmentUserEmail : "Unknown"
        );
        if (recommendation.getUploadedBy() != null && recommendation.getUploadedBy().getEmail() != null) {
            createAndSendNotification(
                    recommendation.getUploadedBy().getEmail(),
                    recommendation.getUploadedBy().getUserId() != null ? recommendation.getUploadedBy().getUserId() : recommendation.getUploadedBy().getEmail(),
                    "Internal Auditor", title, message, NotificationType.RECOMMENDATION_UPDATED, recommendation
            );
        }
    }

    @Transactional(readOnly = true)
    public List<NotificationResponse> getNotificationsByRecipient(String recipientEmail, String authenticatedEmail) {
        NotificationAccessPolicy.requireOwner(recipientEmail, authenticatedEmail);
        return notificationRepository.findByRecipientEmailOrderByCreatedAtDesc(recipientEmail).stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<NotificationResponse> getUnreadNotificationsByRecipient(String recipientEmail, String authenticatedEmail) {
        NotificationAccessPolicy.requireOwner(recipientEmail, authenticatedEmail);
        return notificationRepository.findByRecipientEmailAndIsReadFalseOrderByCreatedAtDesc(recipientEmail).stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public Long getUnreadCount(String recipientEmail, String authenticatedEmail) {
        NotificationAccessPolicy.requireOwner(recipientEmail, authenticatedEmail);
        return notificationRepository.countUnreadByRecipientEmail(recipientEmail);
    }

    @Transactional
    public void markAsRead(Long notificationId, String authenticatedEmail) {
        Notification notification = notificationRepository.findById(notificationId)
                .orElseThrow(() -> new ResourceNotFoundException("Notification not found with id: " + notificationId));
        NotificationAccessPolicy.requireOwner(notification.getRecipientEmail(), authenticatedEmail);
        notification.setIsRead(true);
        notificationRepository.save(notification);
    }

    @Transactional
    public void markAllAsRead(String recipientEmail, String authenticatedEmail) {
        NotificationAccessPolicy.requireOwner(recipientEmail, authenticatedEmail);
        List<Notification> notifications = notificationRepository.findByRecipientEmailAndIsReadFalseOrderByCreatedAtDesc(recipientEmail);
        notifications.forEach(n -> n.setIsRead(true));
        notificationRepository.saveAll(notifications);
    }

    private NotificationResponse mapToResponse(Notification notification) {
        return NotificationResponse.builder()
                .id(notification.getId())
                .recipientEmail(notification.getRecipientEmail())
                .recipientName(notification.getRecipientName())
                .recipientRole(notification.getRecipientRole())
                .title(notification.getTitle())
                .message(notification.getMessage())
                .notificationType(notification.getNotificationType() != null ? notification.getNotificationType().name() : null)
                .recommendationId(notification.getRecommendationId())
                .recommendationNumber(notification.getRecommendationNumber())
                .evidenceId(notification.getEvidenceId())
                .isRead(notification.getIsRead())
                .emailSent(notification.getEmailSent())
                .createdAt(notification.getCreatedAt())
                .build();
    }

    // -------------------------------------------------------------------------
    // Signup request notifications (Tasks 5.1, 5.2, 5.3)
    // -------------------------------------------------------------------------

    /**
     * Notify directors (permanent approvers) plus ADMIN-delegated backup approvers
     * for the request's track that a new signup request needs review.
     */
    @Transactional
    public void notifyDirectorsOfSignupRequest(rra.gov.rw.audit.model.SignupRequest sr) {
        String roleLabel = sr.getRequestedRole().name().replace('_', ' ');
        String title = "New Signup Request — " + roleLabel;
        String message = String.format(
            "A new signup request has been submitted and requires your approval:\n\nUser ID: %s\nRequested Role: %s\nDepartment: %s\n\nPlease review in the User Management screen.",
            sr.getUserId(), roleLabel,
            sr.getDepartment() != null ? sr.getDepartment() : "Not specified"
        );

        List<Role> approverRoles = Arrays.asList(Role.DIRECTOR_IA, Role.TEAM_LEADER_QMS);
        Set<String> notified = new HashSet<>();
        List<User> approvers = new ArrayList<>();
        for (Role r : approverRoles) {
            approvers.addAll(userRepository.findByRole(r));
        }

        // ADMIN-delegated backup approvers only see requests for their own track
        if (sr.getRequestedRole() == Role.INTERNAL_AUDITOR
                || sr.getRequestedRole() == Role.DEPARTMENTAL_STAFF) {
            approvers.addAll(userRepository.findByRoleAndSignupApprovalDelegatedTrue(Role.INTERNAL_AUDITOR));
        } else if (sr.getRequestedRole() == Role.QMS_AUDITOR) {
            approvers.addAll(userRepository.findByRoleAndSignupApprovalDelegatedTrue(Role.QMS_AUDITOR));
        }

        for (User approver : approvers) {
            if (approver.getEmail() == null || !notified.add(approver.getEmail())) continue;
            Notification notification = new Notification();
            notification.setRecipientEmail(approver.getEmail());
            notification.setRecipientName(approver.getUserId() != null ? approver.getUserId() : approver.getEmail());
            notification.setRecipientRole(approver.getRole().name());
            notification.setTitle(title);
            notification.setMessage(message);
            notification.setNotificationType(NotificationType.SIGNUP_REQUEST_RECEIVED);
            notification.setIsRead(false);
            notification = notificationRepository.save(notification);
            if (isEmailDeliverable(approver.getEmail())) {
                try {
                    emailService.sendNotificationEmail(approver.getEmail(), notification.getRecipientName(), title, message);
                    notification.setEmailSent(true);
                    notificationRepository.save(notification);
                } catch (Exception e) {
                    log.error("Failed to send signup request notification to {}: {}", approver.getEmail(), e.getMessage());
                }
            }
        }
    }

    /**
     * Task 5.2 -- Notify the applicant that their signup request was approved.
     */
    @Transactional
    public void notifyApplicantOfApproval(rra.gov.rw.audit.model.SignupRequest sr) {
        String title = "Signup Request Approved";
        String message = String.format(
            "Your signup request has been approved!\n\nUser ID: %s\nRole: %s\n\nYou can now log in to the Audit Recommendation Tracking System.",
            sr.getUserId(), sr.getRequestedRole().name()
        );
        Notification notification = new Notification();
        notification.setRecipientEmail(sr.getEmail());
        notification.setRecipientName(sr.getUserId());
        notification.setRecipientRole(sr.getRequestedRole().name());
        notification.setTitle(title);
        notification.setMessage(message);
        notification.setNotificationType(NotificationType.SIGNUP_REQUEST_DECIDED);
        notification.setIsRead(false);
        notification = notificationRepository.save(notification);
        if (isEmailDeliverable(sr.getEmail())) {
            try {
                emailService.sendNotificationEmail(sr.getEmail(), sr.getUserId(), title, message);
                notification.setEmailSent(true);
                notificationRepository.save(notification);
            } catch (Exception e) {
                log.error("Failed to send approval email to applicant: {}", sr.getEmail(), e);
            }
        }
    }

    /**
     * Task 5.3 -- Notify the applicant that their signup request was rejected.
     */
    @Transactional
    public void notifyApplicantOfRejection(rra.gov.rw.audit.model.SignupRequest sr, String reason) {
        String title = "Signup Request Rejected";
        String message = String.format(
            "Your signup request has been rejected.\n\nUser ID: %s\nRequested Role: %s\nReason: %s\n\nPlease contact your administrator for more information.",
            sr.getUserId(), sr.getRequestedRole().name(),
            reason != null ? reason : "No reason provided"
        );
        Notification notification = new Notification();
        notification.setRecipientEmail(sr.getEmail());
        notification.setRecipientName(sr.getUserId());
        notification.setRecipientRole(sr.getRequestedRole().name());
        notification.setTitle(title);
        notification.setMessage(message);
        notification.setNotificationType(NotificationType.SIGNUP_REQUEST_DECIDED);
        notification.setIsRead(false);
        notification = notificationRepository.save(notification);
        if (isEmailDeliverable(sr.getEmail())) {
            try {
                emailService.sendNotificationEmail(sr.getEmail(), sr.getUserId(), title, message);
                notification.setEmailSent(true);
                notificationRepository.save(notification);
            } catch (Exception e) {
                log.error("Failed to send rejection email to applicant: {}", sr.getEmail(), e);
            }
        }
    }
}
