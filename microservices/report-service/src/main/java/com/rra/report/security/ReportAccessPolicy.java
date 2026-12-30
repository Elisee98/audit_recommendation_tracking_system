package com.rra.report.security;

import java.util.Set;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/**
 * Authorization policy for report endpoints. Mirrors the monolith
 * {@code PermissionUtil.canExportDepartment} and the auditor/management
 * visibility rules. Roles come from the JWT-derived {@code ROLE_} authorities;
 * department comes from the verified {@code department} JWT claim injected by
 * {@link JwtAuthFilter}.
 */
@Component
public class ReportAccessPolicy {

    private static final Set<String> DEPARTMENT_SCOPED_ROLES = Set.of(
            "ROLE_DEPARTMENTAL_STAFF", "ROLE_DIRECTOR", "ROLE_ASSISTANT_COMMISSIONER", "ROLE_COMMISSIONER");

    private static final Set<String> PRIVILEGED_ROLES = Set.of(
            "ROLE_INTERNAL_AUDITOR", "ROLE_QMS_AUDITOR", "ROLE_DIRECTOR_IA", "ROLE_TEAM_LEADER_QMS",
            "ROLE_DIRECTOR", "ROLE_ASSISTANT_COMMISSIONER", "ROLE_COMMISSIONER",
            "ROLE_COMMISSIONER_GENERAL", "ROLE_ADMIN");

    private static final Set<String> MATRIX_ROLES = Set.of(
            "ROLE_DIRECTOR_IA", "ROLE_DIRECTOR", "ROLE_TEAM_LEADER_QMS");

    /** Summary Matrix access: Director IA, Unit Director, Team Leader QMS. */
    public boolean canAccessSummaryMatrix() {
        return hasAnyAuthority(MATRIX_ROLES);
    }

    public void requireSummaryMatrixAccess() {
        if (!canAccessSummaryMatrix()) {
            throw new AccessDeniedException("Summary Matrix requires Director IA, Unit Director or Team Leader QMS role");
        }
    }

    public boolean isDirectorIa() { return hasAnyAuthority(Set.of("ROLE_DIRECTOR_IA")); }

    public boolean isTeamLeaderQms() { return hasAnyAuthority(Set.of("ROLE_TEAM_LEADER_QMS")); }

    /**
     * Unit Director = ROLE_DIRECTOR with a verified subUnit. ASSISTANT_COMMISSIONER
     * and COMMISSIONER are department leadership without unit assignment in the
     * existing model, so they are NOT matrix-authorized (fail closed) even though
     * the User.subUnit column technically exists for every role.
     */
    public boolean isUnitScopedLeader() {
        return hasAnyAuthority(Set.of("ROLE_DIRECTOR"));
    }

    /** True when the current user may only see/export their own department's data. */
    public boolean isDepartmentScoped() {
        return hasAnyAuthority(DEPARTMENT_SCOPED_ROLES);
    }

    /** Auditors, both director tracks, departmental leadership, CGI and ADMIN. */
    public boolean isPrivilegedReportAccess() {
        return hasAnyAuthority(PRIVILEGED_ROLES);
    }

    /** Saved-report administration (list any, view/delete others') is privileged-only. */
    public void requirePrivilegedReportAccess() {
        if (!isPrivilegedReportAccess()) {
            throw new AccessDeniedException("Report administration requires an auditor, management or director role");
        }
    }

    /** Report owner, or privileged roles when the owner differs. */
    public void requireSameUserOrPrivileged(String ownerEmail, String userEmail) {
        if (userEmail != null && ownerEmail != null && userEmail.trim().equalsIgnoreCase(ownerEmail.trim())) {
            return;
        }
        requirePrivilegedReportAccess();
    }

    /**
     * Mirrors the monolith {@code PermissionUtil.canExportDepartment}: a
     * department-scoped user may export only their own department; any other
     * department resolves to an empty dataset (handled by the caller, not a 403).
     */
    public boolean canExportDepartment(String userDepartment, String requestedDepartment) {
        if (requestedDepartment == null || requestedDepartment.isBlank()) {
            return true;
        }
        if (isDepartmentScoped()) {
            return userDepartment != null
                    && userDepartment.trim().equalsIgnoreCase(requestedDepartment.trim());
        }
        return true;
    }

    private boolean hasAnyAuthority(Set<String> authorities) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null) {
            return false;
        }
        return authentication.getAuthorities().stream()
                .anyMatch(authority -> authorities.contains(authority.getAuthority()));
    }
}