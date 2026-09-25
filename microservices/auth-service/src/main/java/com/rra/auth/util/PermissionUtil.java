package com.rra.auth.util;

import java.util.Set;

import com.rra.auth.model.SignupRequest;
import com.rra.auth.model.User;

/**
 * Role/unit permission rules for identity & signup approval. Ported from the
 * monolith {@code PermissionUtil} (identity part); the audit-service carries
 * its own copy for recommendation scoping.
 */
public final class PermissionUtil {

    private static final Set<User.Role> USER_MANAGERS = Set.of(
            User.Role.ADMIN, User.Role.DIRECTOR_IA, User.Role.TEAM_LEADER_QMS);

    private static final Set<User.Role> SIGNUP_APPROVERS = Set.of(
            User.Role.DIRECTOR_IA, User.Role.TEAM_LEADER_QMS);

    private static final Set<User.Role> DEPARTMENT_SCOPED_ROLES = Set.of(
            User.Role.DEPARTMENTAL_STAFF, User.Role.DIRECTOR,
            User.Role.ASSISTANT_COMMISSIONER, User.Role.COMMISSIONER);

    private PermissionUtil() {
    }

    public static boolean canManageUsers(User user) {
        return user != null && USER_MANAGERS.contains(user.getRole());
    }

    public static boolean canApproveSignups(User user) {
        return user != null && SIGNUP_APPROVERS.contains(user.getRole());
    }

    public static String delegationTrack(User.Role role) {
        if (role == User.Role.INTERNAL_AUDITOR) {
            return "AUDIT";
        }
        if (role == User.Role.QMS_AUDITOR) {
            return "QMS";
        }
        return null;
    }

    public static String signupRequestTrack(User.Role requestedRole) {
        if (requestedRole == null) {
            return null;
        }
        if (requestedRole == User.Role.DEPARTMENTAL_STAFF || requestedRole == User.Role.DIRECTOR_IA) {
            return "AUDIT";
        }
        if (requestedRole == User.Role.TEAM_LEADER_QMS) {
            return "QMS";
        }
        return delegationTrack(requestedRole);
    }

    public static String signupApprovalTrack(User.Role role) {
        if (role == User.Role.DIRECTOR_IA) {
            return "AUDIT";
        }
        if (role == User.Role.TEAM_LEADER_QMS) {
            return "QMS";
        }
        return delegationTrack(role);
    }

    public static boolean isDelegatedSignupApprover(User user) {
        return user != null && Boolean.TRUE.equals(user.getSignupApprovalDelegated())
                && delegationTrack(user.getRole()) != null;
    }

    public static boolean canApproveSignupRequest(User approver, SignupRequest request) {
        if (approver == null || request == null) {
            return false;
        }
        boolean approverOk = canApproveSignups(approver) || isDelegatedSignupApprover(approver);
        String approverTrack = signupApprovalTrack(approver.getRole());
        String requestTrack = signupRequestTrack(request.getRequestedRole());
        return approverOk && approverTrack != null && approverTrack.equals(requestTrack);
    }

    public static boolean isDepartmentScopedUser(User user) {
        return user != null && DEPARTMENT_SCOPED_ROLES.contains(user.getRole());
    }
}