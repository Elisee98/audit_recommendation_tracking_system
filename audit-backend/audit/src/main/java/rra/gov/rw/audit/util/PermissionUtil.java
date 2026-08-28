package rra.gov.rw.audit.util;

import rra.gov.rw.audit.model.AuditRecommendation;
import rra.gov.rw.audit.model.AuditRecommendation.RecommendationType;
import rra.gov.rw.audit.model.Role;
import rra.gov.rw.audit.model.User;

/**
 * Central authorization + workflow-routing rules.
 *
 * Exactly seven roles, two parallel tracks (identical behaviour, separated by recommendation type):
 *   - AUDIT track : IA / EA       -> auditor = INTERNAL_AUDITOR , director = DIRECTOR_IA
 *   - QMS   track : QMS_IA/QMS_EA -> auditor = QMS_AUDITOR     , director = TEAM_LEADER_QMS
 *   - Department  : DEPARTMENTAL_STAFF (respond + evidence)
 *   - System      : ADMIN (user management + backups + delegation; NO audit workflow access)
 *
 * ADMIN, Director IA, and Team Leader QMS manage existing user accounts.
 * ADMIN alone creates accounts, manages delegation, and manages database backups.
 * Only directors (and auditors explicitly delegated by ADMIN) may approve signup requests;
 * ADMIN manages the delegation but never approves signup requests directly.
 */
public class PermissionUtil {

    /** IA or EA — Internal / External Audit (not QMS). */
    public static boolean isIAEARecommendation(AuditRecommendation rec) {
        if (rec == null || rec.getRecommendationType() == null) {
            return false;
        }
        RecommendationType t = rec.getRecommendationType();
        return t == RecommendationType.IA || t == RecommendationType.EA;
    }

    /** QMS internal or external audit recommendation. */
    public static boolean isQmsRecommendation(AuditRecommendation rec) {
        if (rec == null || rec.getRecommendationType() == null) {
            return false;
        }
        RecommendationType t = rec.getRecommendationType();
        return t == RecommendationType.QMS_IA || t == RecommendationType.QMS_EA;
    }

    // ----------------------------------------------------------------------
    // Track routing
    // ----------------------------------------------------------------------

    /** The auditor role that owns a recommendation type (creates + 1st validation). */
    public static Role auditorRoleForType(RecommendationType type) {
        if (type == RecommendationType.QMS_IA || type == RecommendationType.QMS_EA) {
            return Role.QMS_AUDITOR;
        }
        return Role.INTERNAL_AUDITOR; // IA, EA, or null default
    }

    /** The director role that owns a recommendation type (dispatch + final validation). */
    public static Role directorRoleForType(RecommendationType type) {
        if (type == RecommendationType.QMS_IA || type == RecommendationType.QMS_EA) {
            return Role.TEAM_LEADER_QMS;
        }
        return Role.DIRECTOR_IA; // IA, EA, or null default
    }

    /** True if this user is the auditor responsible for this recommendation's track. */
    public static boolean isAuditorForRec(User user, AuditRecommendation rec) {
        if (user == null || rec == null) return false;
        return user.getRole() == auditorRoleForType(rec.getRecommendationType());
    }

    /** True if this user is the director responsible for this recommendation's track. */
    public static boolean isDirectorForRec(User user, AuditRecommendation rec) {
        if (user == null || rec == null) return false;
        return user.getRole() == directorRoleForType(rec.getRecommendationType());
    }

    // ----------------------------------------------------------------------
    // Capability checks
    // ----------------------------------------------------------------------

    /** Roles that may create/edit recommendations (track scoping handled elsewhere). */
    public static boolean canUploadOrEditRecommendations(User user) {
        Role role = user.getRole();
        return role == Role.INTERNAL_AUDITOR
            || role == Role.QMS_AUDITOR
            || role == Role.DIRECTOR_IA
            || role == Role.TEAM_LEADER_QMS;
    }

    /** Roles that can edit any recommendation (the directors). */
    public static boolean canEditAnyRecommendation(User user) {
        Role role = user.getRole();
        return role == Role.DIRECTOR_IA || role == Role.TEAM_LEADER_QMS;
    }

    /**
     * Enforce recommendation family on creation:
     *   INTERNAL_AUDITOR / DIRECTOR_IA -> IA or EA only
     *   QMS_AUDITOR / TEAM_LEADER_QMS  -> QMS_IA or QMS_EA only
     */
    public static void validateRecommendationTypeForCreator(User user, RecommendationType type) {
        if (type == null) {
            throw new RuntimeException("Recommendation type is required");
        }
        Role role = user.getRole();
        if (role == Role.INTERNAL_AUDITOR || role == Role.DIRECTOR_IA) {
            if (type != RecommendationType.IA && type != RecommendationType.EA) {
                throw new RuntimeException(
                        "Audit track users can only create Internal Audit (IA) and External Audit (EA) recommendations.");
            }
        }
        if (role == Role.QMS_AUDITOR || role == Role.TEAM_LEADER_QMS) {
            if (type != RecommendationType.QMS_IA && type != RecommendationType.QMS_EA) {
                throw new RuntimeException(
                        "QMS track users can only create Internal QMS (QMS/IA) and External QMS (QMS/EA) recommendations.");
            }
        }
    }

    /** Department users are the auditees — they may only see recommendations once officially dispatched. */
    public static boolean isAuditee(User user) {
        return user != null && user.getRole() == Role.DEPARTMENTAL_STAFF;
    }

    /** A recommendation is considered officially dispatched once it has left the audit team (dispatchedAt set). */
    public static boolean isDispatched(AuditRecommendation rec) {
        return rec != null && rec.getDispatchedAt() != null;
    }

    /**
     * Can the user view a recommendation? Auditors/directors are scoped to their own track;
     * departmental users see their own department (pre-dispatch gating is in the service layer).
     */
    public static boolean canViewRecommendation(User user, AuditRecommendation recommendation) {
        Role role = user.getRole();
        switch (role) {
            case INTERNAL_AUDITOR:
            case DIRECTOR_IA:
                return isIAEARecommendation(recommendation);
            case QMS_AUDITOR:
            case TEAM_LEADER_QMS:
                return isQmsRecommendation(recommendation);
            case COMMISSIONER_GENERAL:
                return true; // full read-only view across all tracks
            case DEPARTMENTAL_STAFF:
                return user.getDepartment() != null
                    && recommendation.getResponsibleDepartment() != null
                    && user.getDepartment().equals(recommendation.getResponsibleDepartment());
            default:
                return false;
        }
    }

    /** Read-only full visibility across all tracks and departments (Commissioner General, ADMIN). */
    public static boolean canViewAllRecommendations(User user) {
        return user != null
                && (user.getRole() == Role.COMMISSIONER_GENERAL || user.getRole() == Role.ADMIN);
    }

    /** Can the user upload evidence for a recommendation? Same scoping as viewing. */
    public static boolean canUploadEvidence(User user, AuditRecommendation recommendation) {
        return canViewRecommendation(user, recommendation);
    }

    /** Roles that can send reminders. */
    public static boolean canSendReminders(User user) {
        Role role = user.getRole();
        return role == Role.INTERNAL_AUDITOR
            || role == Role.QMS_AUDITOR
            || role == Role.DIRECTOR_IA
            || role == Role.TEAM_LEADER_QMS;
    }

    /** Roles that can request meetings (the directors). */
    public static boolean canRequestMeetings(User user) {
        Role role = user.getRole();
        return role == Role.DIRECTOR_IA || role == Role.TEAM_LEADER_QMS;
    }

    /**
     * Roles that can give FINAL validation (the directors).
     * Per-recommendation track check is done with isDirectorForRec().
     */
    public static boolean canValidateRecommendations(User user) {
        Role role = user.getRole();
        return role == Role.DIRECTOR_IA || role == Role.TEAM_LEADER_QMS;
    }

    /** True if this user is any auditor (audit or QMS). */
    public static boolean isAuditor(User user) {
        return user.getRole() == Role.INTERNAL_AUDITOR || user.getRole() == Role.QMS_AUDITOR;
    }

    /** Check if user is the QMS team leader. */
    public static boolean isQMSTeamLeader(User user) {
        return user.getRole() == Role.TEAM_LEADER_QMS;
    }

    /** Existing-user administration; account creation is separately restricted to ADMIN. */
    public static boolean canManageUsers(User user) {
        if (user == null) return false;
        Role role = user.getRole();
        return role == Role.ADMIN || role == Role.DIRECTOR_IA || role == Role.TEAM_LEADER_QMS;
    }

    /** Database backup operations belong to ADMIN only. */
    public static boolean canManageBackups(User user) {
        return user != null && user.getRole() == Role.ADMIN;
    }

    /** System administration (mail self-test, backups, delegation) — ADMIN only. */
    public static boolean isAdmin(User user) {
        return canManageBackups(user);
    }

    /**
     * Permanent signup-approval capability: the two directors only.
     * ADMIN approves nobody directly — it delegates the capability to auditors instead.
     */
    public static boolean canApproveSignups(User user) {
        Role role = user.getRole();
        return role == Role.DIRECTOR_IA || role == Role.TEAM_LEADER_QMS;
    }

    /**
     * The signup-approval track an auditor's delegation applies to.
     * INTERNAL_AUDITOR -> AUDIT (IA/EA), QMS_AUDITOR -> QMS; other roles cannot be delegated.
     */
    public static String delegationTrack(Role role) {
        if (role == Role.INTERNAL_AUDITOR) {
            return "AUDIT";
        }
        if (role == Role.QMS_AUDITOR) {
            return "QMS";
        }
        return null;
    }

    /**
     * The track a signup request belongs to, derived from the requested role.
     * Departmental staff are handled by the AUDIT backup approvers because
     * their signup has no dedicated auditor track of its own.
     */
    public static String signupRequestTrack(Role requestedRole) {
        if (requestedRole == Role.DEPARTMENTAL_STAFF) {
            return "AUDIT";
        }
        if (requestedRole == Role.DIRECTOR_IA) {
            return "AUDIT";
        }
        if (requestedRole == Role.TEAM_LEADER_QMS) {
            return "QMS";
        }
        return delegationTrack(requestedRole);
    }

    /** Approval track for a permanent director or an auditor delegate. */
    public static String signupApprovalTrack(Role role) {
        if (role == Role.DIRECTOR_IA) return "AUDIT";
        if (role == Role.TEAM_LEADER_QMS) return "QMS";
        return delegationTrack(role);
    }

    /** True only for auditors explicitly delegated signup approval by ADMIN. */
    public static boolean isDelegatedSignupApprover(User user) {
        if (user == null) {
            return false;
        }
        return Boolean.TRUE.equals(user.getSignupApprovalDelegated())
                && delegationTrack(user.getRole()) != null;
    }

    /**
     * Signup-approval authorization for a specific request:
     * directors and delegated auditors approve requests for their own track only.
     * Departmental staff requests belong to the AUDIT track.
     */
    public static boolean canApproveSignupRequest(User user, rra.gov.rw.audit.model.SignupRequest sr) {
        if (user == null || sr == null || sr.getRequestedRole() == null) {
            return false;
        }
        if (!canApproveSignups(user) && !isDelegatedSignupApprover(user)) {
            return false;
        }
        String approverTrack = signupApprovalTrack(user.getRole());
        String requestTrack = signupRequestTrack(sr.getRequestedRole());
        return approverTrack != null && approverTrack.equals(requestTrack);
    }

    /** Departmental users (the single departmental role). */
    public static boolean isDepartmentalUser(User user) {
        return user.getRole() == Role.DEPARTMENTAL_STAFF;
    }

    /**
     * Commissioner General — read-only view of all recommendations across both tracks,
     * plus PDF/Excel export. No create, edit, dispatch, validate, or manage-users access.
     */
    public static boolean isCommissionerGeneral(User user) {
        return user.getRole() == Role.COMMISSIONER_GENERAL;
    }

    /** Department users submit evidence without a recommendation; auditors link it later. */
    public static boolean canUploadStandaloneDepartmentEvidence(User user) {
        return isDepartmentalUser(user) && user.getDepartment() != null && !user.getDepartment().isBlank();
    }

    public static boolean canRespondToRecommendation(User user, AuditRecommendation recommendation) {
        Role role = user.getRole();
        if (role != Role.DEPARTMENTAL_STAFF) {
            return false;
        }
        return user.getDepartment() != null
            && recommendation.getResponsibleDepartment() != null
            && user.getDepartment().trim().equalsIgnoreCase(recommendation.getResponsibleDepartment().trim());
    }
}
