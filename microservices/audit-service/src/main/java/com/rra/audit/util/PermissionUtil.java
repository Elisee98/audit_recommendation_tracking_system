package com.rra.audit.util;

import java.util.Set;

import com.rra.audit.exception.BusinessRuleException;
import com.rra.audit.model.AuditRecommendation;
import com.rra.audit.model.AuditRecommendation.RecommendationType;
import com.rra.audit.model.Role;
import com.rra.audit.model.UserInfo;

/**
 * Central authorization + workflow-routing rules for audit-recommendations.
 * Ported from the monolith {@code rra.gov.rw.audit.util.PermissionUtil}.
 * All methods accept {@link UserInfo} instead of the monolith {@code User} entity.
 */
public final class PermissionUtil {

    private PermissionUtil() {
    }

    /** IA or EA — Internal / External Audit (not QMS). */
    public static boolean isInternalAuditRecommendation(AuditRecommendation rec) {
        if (rec == null || rec.getRecommendationType() == null) return false;
        RecommendationType t = rec.getRecommendationType();
        return t == RecommendationType.IA || t == RecommendationType.EA || t == RecommendationType.OAG;
    }

    /** QMS internal or external audit recommendation. */
    public static boolean isQmsRecommendation(AuditRecommendation rec) {
        if (rec == null || rec.getRecommendationType() == null) return false;
        RecommendationType t = rec.getRecommendationType();
        return t == RecommendationType.QMS_IA || t == RecommendationType.QMS_EA;
    }

    // ----------------------------------------------------------------------
    // Track routing
    // ----------------------------------------------------------------------

    public static Role auditorRoleForType(RecommendationType type) {
        if (type == RecommendationType.QMS_IA || type == RecommendationType.QMS_EA) {
            return Role.QMS_AUDITOR;
        }
        return Role.INTERNAL_AUDITOR;
    }

    public static Role directorRoleForType(RecommendationType type) {
        if (type == RecommendationType.QMS_IA || type == RecommendationType.QMS_EA) {
            return Role.TEAM_LEADER_QMS;
        }
        return Role.DIRECTOR_IA;
    }

    public static AuditRecommendation.WorkflowStatus initialDispatchStatus(RecommendationType type) {
        return directorRoleForType(type) == Role.TEAM_LEADER_QMS
                ? AuditRecommendation.WorkflowStatus.PENDING_DISPATCH
                : AuditRecommendation.WorkflowStatus.FORWARDED_TO_INTERNAL_AUDIT;
    }

    public static boolean isAuditorForRec(UserInfo user, AuditRecommendation rec) {
        if (user == null || rec == null) return false;
        return user.getRole() == auditorRoleForType(rec.getRecommendationType());
    }

    /** Workflow statuses in which an auditor still owns the record for action. */
    public static final Set<AuditRecommendation.WorkflowStatus> AUDIT_QUEUE_STATUSES = Set.of(
            AuditRecommendation.WorkflowStatus.FORWARDED_TO_INTERNAL_AUDIT,
            AuditRecommendation.WorkflowStatus.SUBMITTED_FOR_VALIDATION,
            AuditRecommendation.WorkflowStatus.AUDITOR_VALIDATED,
            AuditRecommendation.WorkflowStatus.PROPOSED_TO_DIRECTOR,
            AuditRecommendation.WorkflowStatus.RETURNED_TO_AUDITOR,
            AuditRecommendation.WorkflowStatus.RETURNED_BY_DIRECTOR);

    /**
     * Transitions on which the owner (uploader + assigned auditor) is told the
     * record moved. RETURNED_TO_AUDITOR and RETURNED_TO_FOCAL_PERSON are
     * excluded: their existing notifications already cover the right people.
     */
    public static final Set<AuditRecommendation.WorkflowStatus> VALIDATION_OWNER_NOTIFY_STATUSES = Set.of(
            AuditRecommendation.WorkflowStatus.SUBMITTED_FOR_VALIDATION,
            AuditRecommendation.WorkflowStatus.AUDITOR_VALIDATED,
            AuditRecommendation.WorkflowStatus.PROPOSED_TO_DIRECTOR,
            AuditRecommendation.WorkflowStatus.VALIDATED_BY_DIRECTOR,
            AuditRecommendation.WorkflowStatus.RETURNED_BY_AUDITOR,
            AuditRecommendation.WorkflowStatus.RETURNED_BY_DIRECTOR);

    /**
     * Auditor queue rule. An auditor sees a recommendation only when they are
     * the department's assigned responsible auditor for it, or a department
     * staff member assigned to it as an auditee. The uploader is never the
     * default queue owner; they stay recorded for history.
     */
    public static boolean isAuditorForQueue(UserInfo user, AuditRecommendation rec) {
        if (user == null || rec == null) return false;
        Role role = user.getRole();
        if (role == Role.INTERNAL_AUDITOR || role == Role.QMS_AUDITOR) {
            return isAuditorForAssignment(user, rec);
        }
        if (role == Role.DEPARTMENTAL_STAFF) {
            return isAssignedAuditee(user, rec);
        }
        if (isDepartmentalLeader(user)) {
            return canViewInDepartmentQueue(user, rec);
        }
        return true;
    }

    /**
     * The department's responsible auditor for this recommendation. The creator
     * is recorded for history but never gates the queue on their own creation.
     */
    public static boolean isAuditorForAssignment(UserInfo user, AuditRecommendation rec) {
        if (user == null || rec == null) return false;
        String me = user.getEmail() != null ? user.getEmail().trim().toLowerCase() : null;
        if (me == null) return false;
        return hasText(rec.getAssignedAuditorEmails())
                && java.util.Arrays.stream(rec.getAssignedAuditorEmails().split(","))
                .map(String::trim).map(String::toLowerCase)
                .collect(java.util.stream.Collectors.toSet())
                .contains(me);
    }

    /**
     * The department's responsible auditor for this recommendation. The creator
     * is recorded for history but never gates the queue on their own creation.
     */
    public static boolean isDirectorForRec(UserInfo user, AuditRecommendation rec) {
        if (user == null || rec == null) return false;
        return user.getRole() == directorRoleForType(rec.getRecommendationType());
    }

    // ----------------------------------------------------------------------
    // Capability checks
    // ----------------------------------------------------------------------

    public static boolean canUploadOrEditRecommendations(UserInfo user) {
        if (user == null) return false;
        Role role = user.getRole();
        // Directors submit via IA review; a stale/legacy JWT without a role claim
        // must not silently pass — it fails closed here and the 403 message tells
        // the caller to re-login.
        if (role == null) return false;
        return role == Role.INTERNAL_AUDITOR
                || role == Role.QMS_AUDITOR
                || role == Role.DIRECTOR_IA
                || role == Role.TEAM_LEADER_QMS;
    }

    public static boolean canEditAnyRecommendation(UserInfo user) {
        if (user == null) return false;
        Role role = user.getRole();
        return role == Role.DIRECTOR_IA || role == Role.TEAM_LEADER_QMS;
    }

    public static void validateRecommendationTypeForCreator(UserInfo user, RecommendationType type) {
        if (type == null) {
            throw new BusinessRuleException("Recommendation type is required");
        }
        Role role = user.getRole();
        if (role == Role.INTERNAL_AUDITOR || role == Role.DIRECTOR_IA) {
            if (type != RecommendationType.IA && type != RecommendationType.EA && type != RecommendationType.OAG) {
                throw new BusinessRuleException(
                        "Audit track users can only create Internal Audit (IA), External Audit (EA) and OAG recommendations.");
            }
        }
        if (role == Role.QMS_AUDITOR || role == Role.TEAM_LEADER_QMS) {
            if (type != RecommendationType.QMS_IA && type != RecommendationType.QMS_EA) {
                throw new BusinessRuleException(
                        "QMS track users can only create Internal QMS (QMS/IA) and External QMS (QMS/EA) recommendations.");
            }
        }
    }

    public static boolean isAuditee(UserInfo user) {
        return user != null && user.getRole() == Role.DEPARTMENTAL_STAFF;
    }

    public static boolean isDispatched(AuditRecommendation rec) {
        return rec != null && rec.getDispatchedAt() != null;
    }

    public static boolean usesGranularRouting(AuditRecommendation rec) {
        return rec != null
                && (hasText(rec.getTargetDepartment())
                || hasText(rec.getTargetDivision())
                || hasText(rec.getTargetUnit()));
    }

    public static boolean isOfficiallyDispatched(AuditRecommendation rec) {
        if (rec == null) return false;
        if (isDispatched(rec)) return true;
        AuditRecommendation.WorkflowStatus status = rec.getWorkflowStatus();
        if (status == null) return false;
        switch (status) {
            case DRAFT:
            case PENDING_DISPATCH:
            case FORWARDED_TO_INTERNAL_AUDIT:
            case RETURNED_TO_AUDITOR:
                return false;
            default:
                return true;
        }
    }

    public static boolean canViewInDepartmentQueue(UserInfo user, AuditRecommendation rec) {
        if (user == null || rec == null) return false;
        boolean sameDepartment = isSameDepartment(user, rec.getResponsibleDepartment())
                || isSameDepartment(user, rec.getTargetDepartment());
        if (!sameDepartment) return false;
        if (!unitScopedMatch(user, rec)) return false;
        if (usesGranularRouting(rec)) {
            return isOfficiallyDispatched(rec);
        }
        return true;
    }

    private static boolean hasText(String value) {
        return value != null && !value.trim().isEmpty();
    }

    public static boolean canViewRecommendation(UserInfo user, AuditRecommendation recommendation) {
        if (user == null) return false;
        Role role = user.getRole();
        switch (role) {
            case INTERNAL_AUDITOR:
            case DIRECTOR_IA:
                return isInternalAuditRecommendation(recommendation);
            case QMS_AUDITOR:
            case TEAM_LEADER_QMS:
                return isQmsRecommendation(recommendation);
            case COMMISSIONER_GENERAL:
                return true;
            case DEPARTMENTAL_STAFF:
            case DIRECTOR:
            case ASSISTANT_COMMISSIONER:
            case COMMISSIONER:
                if (user.getDepartment() == null) return false;
                if (!isSameDepartment(user, recommendation.getResponsibleDepartment())
                        && !isSameDepartment(user, recommendation.getTargetDepartment())) {
                    return false;
                }
                if (!unitScopedMatch(user, recommendation)) return false;
                if (usesGranularRouting(recommendation)) {
                    return isOfficiallyDispatched(recommendation);
                }
                return true;
            default:
                return false;
        }
    }

    public static boolean canViewAllRecommendations(UserInfo user) {
        return user != null
                && (user.getRole() == Role.COMMISSIONER_GENERAL || user.getRole() == Role.ADMIN);
    }

    public static boolean canUploadEvidence(UserInfo user, AuditRecommendation recommendation) {
        return canViewRecommendation(user, recommendation);
    }

    public static boolean canSendReminders(UserInfo user) {
        if (user == null) return false;
        Role role = user.getRole();
        return role == Role.INTERNAL_AUDITOR
                || role == Role.QMS_AUDITOR
                || role == Role.DIRECTOR_IA
                || role == Role.TEAM_LEADER_QMS;
    }

    public static boolean canRequestMeetings(UserInfo user) {
        if (user == null) return false;
        Role role = user.getRole();
        return role == Role.DIRECTOR_IA || role == Role.TEAM_LEADER_QMS;
    }

    public static boolean canValidateRecommendations(UserInfo user) {
        if (user == null) return false;
        Role role = user.getRole();
        return role == Role.DIRECTOR_IA || role == Role.TEAM_LEADER_QMS;
    }

    public static boolean isAuditor(UserInfo user) {
        return user != null && (user.getRole() == Role.INTERNAL_AUDITOR || user.getRole() == Role.QMS_AUDITOR);
    }

    public static boolean isQMSTeamLeader(UserInfo user) {
        return user != null && user.getRole() == Role.TEAM_LEADER_QMS;
    }

    public static boolean canManageUsers(UserInfo user) {
        if (user == null) return false;
        Role role = user.getRole();
        return role == Role.ADMIN || role == Role.DIRECTOR_IA || role == Role.TEAM_LEADER_QMS;
    }

    public static boolean canManageBackups(UserInfo user) {
        return user != null && user.getRole() == Role.ADMIN;
    }

    public static boolean isAdmin(UserInfo user) {
        return canManageBackups(user);
    }

    public static boolean canApproveSignups(UserInfo user) {
        if (user == null) return false;
        Role role = user.getRole();
        return role == Role.DIRECTOR_IA || role == Role.TEAM_LEADER_QMS;
    }

    public static String delegationTrack(Role role) {
        if (role == Role.INTERNAL_AUDITOR) return "AUDIT";
        if (role == Role.QMS_AUDITOR) return "QMS";
        return null;
    }

    public static String signupRequestTrack(Role requestedRole) {
        if (requestedRole == Role.DEPARTMENTAL_STAFF || requestedRole == Role.DIRECTOR_IA) return "AUDIT";
        if (requestedRole == Role.TEAM_LEADER_QMS) return "QMS";
        return delegationTrack(requestedRole);
    }

    public static String signupApprovalTrack(Role role) {
        if (role == Role.DIRECTOR_IA) return "AUDIT";
        if (role == Role.TEAM_LEADER_QMS) return "QMS";
        return delegationTrack(role);
    }

    public static boolean isDelegatedSignupApprover(UserInfo user) {
        if (user == null) return false;
        return Boolean.TRUE.equals(user.getSignupApprovalDelegated())
                && delegationTrack(user.getRole()) != null;
    }

    public static boolean isDepartmentalUser(UserInfo user) {
        return user != null && user.getRole() == Role.DEPARTMENTAL_STAFF;
    }

    public static boolean isDepartmentalLeadershipRole(Role role) {
        return role == Role.DIRECTOR
                || role == Role.ASSISTANT_COMMISSIONER
                || role == Role.COMMISSIONER;
    }

    public static boolean isDepartmentalLeader(UserInfo user) {
        return user != null && isDepartmentalLeadershipRole(user.getRole());
    }

    public static boolean isDepartmentScopedUser(UserInfo user) {
        return isDepartmentalUser(user) || isDepartmentalLeader(user);
    }

    public static boolean isInternalAuditDirector(UserInfo user) {
        return user != null && user.getRole() == Role.DIRECTOR_IA;
    }

    public static boolean isSameDepartment(UserInfo user, String department) {
        return user != null
                && user.getDepartment() != null
                && department != null
                && user.getDepartment().trim().equalsIgnoreCase(department.trim());
    }

    public static String recommendationUnit(AuditRecommendation rec) {
        if (rec == null) return null;
        if (hasText(rec.getTargetUnit())) return rec.getTargetUnit().trim();
        return hasText(rec.getResponsibleUnit()) ? rec.getResponsibleUnit().trim() : null;
    }

    public static boolean unitScopedMatch(UserInfo user, AuditRecommendation rec) {
        if (user == null || !isDepartmentalLeader(user) || !hasText(user.getSubUnit())) return true;
        String unit = recommendationUnit(rec);
        if (!hasText(unit)) return true;
        String directorUnit = user.getSubUnit().trim();
        String recommendationUnit = unit.trim();
        return recommendationUnit.equalsIgnoreCase(directorUnit)
                || recommendationUnit.regionMatches(true, 0, directorUnit + " - ", 0, directorUnit.length() + 3);
    }

    public static boolean canExportDepartment(UserInfo user, String department) {
        if (user == null) return false;
        if (department == null || department.isBlank()) return true;
        if (isDepartmentScopedUser(user)) return isSameDepartment(user, department);
        return true;
    }

    public static boolean isCommissionerGeneral(UserInfo user) {
        return user != null && user.getRole() == Role.COMMISSIONER_GENERAL;
    }

    public static boolean canUploadStandaloneDepartmentEvidence(UserInfo user) {
        return isDepartmentalUser(user) && user.getDepartment() != null && !user.getDepartment().isBlank();
    }

    public static boolean canRespondToRecommendation(UserInfo user, AuditRecommendation recommendation) {
        if (user == null || user.getRole() != Role.DEPARTMENTAL_STAFF) return false;
        return user.getDepartment() != null
                && recommendation.getResponsibleDepartment() != null
                && user.getDepartment().trim().equalsIgnoreCase(recommendation.getResponsibleDepartment().trim());
    }

    public static boolean isAssignedAuditee(UserInfo user, AuditRecommendation rec) {
        if (user == null || rec == null) return false;
        if (!hasText(rec.getAssignedAuditeeIds())
                && !hasText(rec.getAssignedImplementingStaff())
                && !hasText(rec.getAssignedFocalPerson())) {
            return false;
        }
        String userId = user.getUserId() != null ? user.getUserId().trim() : null;
        String id = user.getId() != null ? String.valueOf(user.getId()) : null;
        String email = user.getEmail() != null ? user.getEmail().trim() : null;

        boolean matchedByAuditeeIds = hasText(rec.getAssignedAuditeeIds())
                && java.util.Arrays.stream(rec.getAssignedAuditeeIds().split(","))
                        .map(String::trim)
                        .anyMatch(s -> s.equals(userId) || (id != null && s.equals(id)));
        boolean matchedByStaffEmails = hasText(rec.getAssignedImplementingStaff())
                && java.util.Arrays.stream(rec.getAssignedImplementingStaff().split(";"))
                        .map(String::trim)
                        .anyMatch(s -> !s.isEmpty() && s.equalsIgnoreCase(email));
        boolean matchedByFocalPerson = hasText(rec.getAssignedFocalPerson())
                && rec.getAssignedFocalPerson().trim().equalsIgnoreCase(email);
        return matchedByAuditeeIds || matchedByStaffEmails || matchedByFocalPerson;
    }
}
