package com.rra.audit.service;

import java.util.List;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.stream.Collectors;

import com.rra.audit.client.NotificationClient;
import com.rra.audit.client.UserClient;
import com.rra.audit.model.AuditRecommendation;
import com.rra.audit.model.Role;
import com.rra.audit.model.UserInfo;
import com.rra.audit.util.PermissionUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Recipient resolution + fan-out for recommendation workflow events.
 * Mirrors the monolith {@code NotificationService} recipient rules but resolves
 * users across the auth-service REST boundary instead of a local user table.
 * Every send is best-effort through {@link NotificationClient}.
 */
@Service
public class RecommendationNotificationService {

    private static final Logger log = LoggerFactory.getLogger(RecommendationNotificationService.class);

    private final UserClient userClient;
    private final NotificationClient notificationClient;

    public RecommendationNotificationService(UserClient userClient, NotificationClient notificationClient) {
        this.userClient = userClient;
        this.notificationClient = notificationClient;
    }

    public void notifyDirectorsOfNewRecommendation(AuditRecommendation rec, String authToken) {
        Role directorRole = PermissionUtil.directorRoleForType(rec.getRecommendationType());
        for (UserInfo u : usersByRole(directorRole.name(), authToken)) {
            notificationClient.notifyDirectorsOfNewRecommendation(
                    u.getEmail(), rec.getRecommendationNumber(), rec.getId(), rec.getFindingTitle(),
                    rec.getRecommendationType() != null ? rec.getRecommendationType().name() : "-",
                    rec.getResponsibleDepartment() != null ? rec.getResponsibleDepartment() : "Not specified",
                    authToken);
        }
    }

public void notifyDepartmentOfDispatch(AuditRecommendation rec, String authToken) {
    String dept = rec.getResponsibleDepartment();
    if (dept == null || dept.isBlank()) return;
    for (UserInfo u : usersByDepartment(dept, authToken)) {
        if (isAuditTeam(u) || isUploader(u, rec)) continue;
        notificationClient.notifyDepartmentOfDispatch(
            u.getEmail(), rec.getRecommendationNumber(), rec.getId(), rec.getFindingTitle(), dept, authToken);
    }
}

/**
 * FYI to the department's responsible auditor, alongside the department-staff
 * dispatch notification. Not an action-required message — the auditor acts only
 * once the department submits evidence (notifyRecommendationSubmitted).
 */
public void notifyResponsibleAuditorOfDispatch(AuditRecommendation rec, String authToken) {
    String dept = rec.getResponsibleDepartment();
    if (dept == null || dept.isBlank()) return;
    LinkedHashSet<String> recipients = new LinkedHashSet<>();
    for (String auditorEmail : userClient.findResponsibleAuditors(dept, authToken)) {
        if (auditorEmail != null && !auditorEmail.isBlank()) recipients.add(auditorEmail);
    }
    for (String recipient : recipients) {
        notificationClient.notifyResponsibleAuditorOfDispatch(recipient, rec.getRecommendationNumber(),
            rec.getId(), rec.getFindingTitle(), dept, authToken);
    }
}

    public void notifyFocalPersonOfDispatch(AuditRecommendation rec, String focalEmail, String authToken) {
        notificationClient.notifyAuditeesOfAssignment(focalEmail, rec.getRecommendationNumber(), rec.getId(),
                rec.getFindingTitle(), rec.getResponsibleDepartment(), authToken);
    }

    public void notifyRecommendationSubmitted(AuditRecommendation rec, String authToken) {
        String dept = rec.getResponsibleDepartment() != null ? rec.getResponsibleDepartment() : "Not specified";
        LinkedHashSet<String> recipients = new LinkedHashSet<>();
        for (String auditorEmail : userClient.findResponsibleAuditors(rec.getResponsibleDepartment(), authToken)) {
            if (auditorEmail != null && !auditorEmail.isBlank()) recipients.add(auditorEmail);
        }
        for (String recipient : recipients) {
            notificationClient.notifyRecommendationSubmitted(recipient, rec.getRecommendationNumber(),
                    rec.getId(), rec.getFindingTitle(), dept, authToken);
        }
    }

    public void notifyRecommendationValidated(AuditRecommendation rec, String authToken) {
        String dept = rec.getResponsibleDepartment() != null ? rec.getResponsibleDepartment() : "Not specified";
        String validation = rec.getValidationStatus() != null
                ? rec.getValidationStatus().name().replace("_", " ") : "Unknown";
        if (rec.getUploadedByUserEmail() != null) {
            notificationClient.notifyRecommendationValidated(
                    rec.getUploadedByUserEmail(), rec.getRecommendationNumber(), rec.getId(), rec.getFindingTitle(),
                    dept, validation, authToken);
        }
        for (UserInfo u : usersByDepartment(rec.getResponsibleDepartment(), authToken)) {
            if (isAuditTeam(u) || isUploader(u, rec)) continue;
            notificationClient.notifyRecommendationValidated(
                    u.getEmail(), rec.getRecommendationNumber(), rec.getId(), rec.getFindingTitle(),
                    dept, validation, authToken);
        }
        notifyManagement(rec, authToken, u ->
                notificationClient.notifyRecommendationValidated(
                        u.getEmail(), rec.getRecommendationNumber(), rec.getId(), rec.getFindingTitle(),
                        dept, validation, authToken));
    }

    public void notifyRecommendationReturnedToAuditor(AuditRecommendation rec, String authToken) {
        if (rec.getUploadedByUserEmail() != null) {
            notificationClient.notifyRecommendationReturnedToAuditor(
                    rec.getUploadedByUserEmail(), rec.getRecommendationNumber(), rec.getId(), rec.getFindingTitle(),
                    rec.getResponsibleDepartment() != null ? rec.getResponsibleDepartment() : "Not specified",
                    rec.getDirectorComment() != null ? rec.getDirectorComment() : "No reason provided",
                    authToken);
        }
    }

    public void notifyDepartmentOfReturn(AuditRecommendation rec, String returnComment, String authToken) {
        String dept = rec.getResponsibleDepartment();
        if (dept == null || dept.isBlank()) return;
        String comment = returnComment != null ? returnComment : "";
        for (UserInfo u : usersByDepartment(dept, authToken)) {
            if (u.getRole() != Role.DEPARTMENTAL_STAFF) continue;
            notificationClient.notifyDepartmentOfReturn(
                    u.getEmail(), rec.getRecommendationNumber(), rec.getId(), rec.getFindingTitle(), comment, authToken);
        }
    }

    // ------------------------------------------------------------------
    // Recipient helpers
    // ------------------------------------------------------------------

    /**
     * Assignment-stage notification: tells the department's responsible auditor
     * that the recommendation is now in their queue. RecId lets the bell route
     * to the record.
     */
    public void notifyResponsibleAuditorOfAssignment(AuditRecommendation rec, String authToken) {
        if (rec == null) return;
        Set<String> recipients = assignedAuditorEmails(rec);
        if (recipients.isEmpty()) return;
        String dept = rec.getResponsibleDepartment() != null ? rec.getResponsibleDepartment() : "Not specified";
        for (String recipient : recipients) {
            notificationClient.notifyResponsibleAuditorOfAssignment(
                    recipient, rec.getRecommendationNumber(), rec.getId(), rec.getFindingTitle(), dept, authToken);
        }
    }

    /**
     * Validation-stage notification to the recommendation's owner: the uploader
     * (recorded for history) plus the assigned responsible auditor. Fired when
     * the record enters a validation stage; the existing department/management
     * fan-outs are untouched.
     */
    public void notifyOwnerOfValidation(AuditRecommendation rec, String authToken) {
        if (rec == null) return;
        LinkedHashSet<String> recipients = new LinkedHashSet<>(assignedAuditorEmails(rec));
        if (rec.getUploadedByUserEmail() != null) recipients.add(rec.getUploadedByUserEmail());
        if (recipients.isEmpty()) return;
        String dept = rec.getResponsibleDepartment() != null ? rec.getResponsibleDepartment() : "Not specified";
        String status = rec.getWorkflowStatus() != null ? rec.getWorkflowStatus().name() : "UNKNOWN";
        for (String recipient : recipients) {
            notificationClient.notifyValidationStage(
                    recipient, rec.getRecommendationNumber(), rec.getId(), rec.getFindingTitle(), dept, status, authToken);
        }
    }

    /** Assigned responsible auditor emails from the recommendation (csv). */
    private Set<String> assignedAuditorEmails(AuditRecommendation rec) {
        if (rec == null || rec.getAssignedAuditorEmails() == null || rec.getAssignedAuditorEmails().isBlank()) {
            return Set.of();
        }
        return java.util.Arrays.stream(rec.getAssignedAuditorEmails().split(","))
                .map(String::trim).filter(s -> !s.isEmpty())
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    private List<UserInfo> usersByRole(String role, String authToken) {
        return userClient.findByRole(role, authToken).stream()
                .map(CurrentUserContext::fromMap)
                .filter(u -> u.getEmail() != null)
                .collect(Collectors.toList());
    }

    private List<UserInfo> usersByDepartment(String department, String authToken) {
        return userClient.findByDepartment(department, authToken).stream()
                .map(CurrentUserContext::fromMap)
                .filter(u -> u.getEmail() != null)
                .collect(Collectors.toList());
    }

    private void notifyManagement(AuditRecommendation rec, String authToken, java.util.function.Consumer<UserInfo> send) {
        for (Role role : List.of(Role.INTERNAL_AUDITOR, Role.QMS_AUDITOR, Role.DIRECTOR_IA, Role.TEAM_LEADER_QMS)) {
            for (UserInfo u : usersByRole(role.name(), authToken)) {
                if (isUploader(u, rec)) continue;
                send.accept(u);
            }
        }
    }

    private boolean isAuditTeam(UserInfo u) {
        return u.getRole() == Role.INTERNAL_AUDITOR || u.getRole() == Role.QMS_AUDITOR
                || u.getRole() == Role.DIRECTOR_IA || u.getRole() == Role.TEAM_LEADER_QMS;
    }

    private boolean isUploader(UserInfo u, AuditRecommendation rec) {
        return rec.getUploadedByUserEmail() != null
                && rec.getUploadedByUserEmail().equalsIgnoreCase(u.getEmail());
    }
}
