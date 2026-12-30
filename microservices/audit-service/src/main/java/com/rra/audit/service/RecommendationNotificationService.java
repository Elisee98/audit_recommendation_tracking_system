package com.rra.audit.service;

import java.util.List;
import java.util.Map;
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

    public void notifyDepartmentDirectorOfDispatch(AuditRecommendation rec, String authToken) {
        String dept = rec.getResponsibleDepartment();
        if (dept == null || dept.isBlank()) return;
        Map<String, Object> director = userClient.findDirectorByDepartment(dept, authToken);
        if (director != null && director.get("email") != null) {
            notificationClient.notifyDepartmentDirectorOfDispatch(
                    (String) director.get("email"), rec.getRecommendationNumber(), rec.getId(), rec.getFindingTitle(), dept, authToken);
        }
    }

    public void notifyDepartmentStaffOfDispatch(AuditRecommendation rec, String authToken) {
        String dept = rec.getResponsibleDepartment();
        if (dept == null || dept.isBlank()) return;
        for (UserInfo u : usersByDepartment(dept, authToken)) {
            if (u.getRole() != Role.DEPARTMENTAL_STAFF || isUploader(u, rec)) continue;
            notificationClient.notifyDepartmentStaffOfDispatch(
                    u.getEmail(), rec.getRecommendationNumber(), rec.getId(), rec.getFindingTitle(), dept, authToken);
        }
    }

    public void notifyAuditeesOfAssignment(AuditRecommendation rec, List<UserInfo> auditees, String authToken) {
        String dept = rec.getResponsibleDepartment();
        for (UserInfo a : auditees) {
            if (a.getEmail() == null) continue;
            notificationClient.notifyAuditeesOfAssignment(
                    a.getEmail(), rec.getRecommendationNumber(), rec.getId(), rec.getFindingTitle(),
                    dept != null ? dept : "Not specified", authToken);
        }
    }

    public void notifyRecommendationSubmitted(AuditRecommendation rec, String authToken) {
        String dept = rec.getResponsibleDepartment() != null ? rec.getResponsibleDepartment() : "Not specified";
        if (rec.getValidationAuditor() != null && !rec.getValidationAuditor().isBlank()) {
            notificationClient.notifyRecommendationSubmitted(
                    rec.getValidationAuditor(), rec.getRecommendationNumber(), rec.getId(), rec.getFindingTitle(), dept, authToken);
        }
        String directorRole = PermissionUtil.directorRoleForType(rec.getRecommendationType()).name();
        for (UserInfo u : usersByRole(directorRole, authToken)) {
            notificationClient.notifyRecommendationSubmitted(
                    u.getEmail(), rec.getRecommendationNumber(), rec.getId(), rec.getFindingTitle(), dept, authToken);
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