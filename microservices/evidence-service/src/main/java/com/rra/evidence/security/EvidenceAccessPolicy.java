package com.rra.evidence.security;

import java.util.Set;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/**
 * Authorization policy for evidence endpoints. Mirrors the monolith's evidence
 * rules (auditors/directors may review any submission; departmental staff see
 * their own submissions plus their department's standalone submissions; ADMIN
 * and COMMISSIONER_GENERAL retain full read access). Denials surface as 403
 * via AccessDeniedException.
 */
@Component
public class EvidenceAccessPolicy {

    private static final Set<String> PRIVILEGED_ROLES = Set.of(
            "ROLE_INTERNAL_AUDITOR", "ROLE_QMS_AUDITOR", "ROLE_DIRECTOR_IA", "ROLE_TEAM_LEADER_QMS",
            "ROLE_ADMIN", "ROLE_COMMISSIONER_GENERAL");

    private static final Set<String> AUDIT_TRACK_ROLES = Set.of(
            "ROLE_INTERNAL_AUDITOR", "ROLE_QMS_AUDITOR", "ROLE_DIRECTOR_IA", "ROLE_TEAM_LEADER_QMS");

    /** Mirrors the monolith {@code PermissionUtil.isDepartmentalUser} (DEPARTMENTAL_STAFF only). */
    private static final Set<String> DEPARTMENTAL_UPLOAD_ROLES = Set.of("ROLE_DEPARTMENTAL_STAFF");

    public boolean isPrivilegedEvidenceAccess() {
        return hasAnyAuthority(PRIVILEGED_ROLES);
    }

    public boolean isAuditTrackRole() {
        return hasAnyAuthority(AUDIT_TRACK_ROLES);
    }

    /** Auditor-facing lists (pending/all) and evidence-linking are audit-track only. */
    public void requireAuditTrack() {
        if (!isAuditTrackRole()) {
            throw new AccessDeniedException("Auditor access required");
        }
    }

    /** True only for departmental staff — the monolith's {@code canUploadStandaloneDepartmentEvidence}. */
    public boolean isDepartmentalUser() {
        return hasAnyAuthority(DEPARTMENTAL_UPLOAD_ROLES);
    }

    /**
     * Submitting pre-recommendation department evidence is a departmental-staff
     * action. Mirrors the monolith
     * {@code PermissionUtil.canUploadStandaloneDepartmentEvidence}; the
     * "department must be present" half of that predicate is enforced by the
     * caller, which owns the JWT department claim.
     */
    public void requireDepartmentalEvidenceUpload() {
        if (!isDepartmentalUser()) {
            throw new AccessDeniedException("You do not have permission to submit department evidence");
        }
    }

    /** Unfiltered evidence administration lists are privileged-only. */
    public void requirePrivilegedEvidenceAccess() {
        if (!isPrivilegedEvidenceAccess()) {
            throw new AccessDeniedException("Evidence administration requires an auditor, director or administrative role");
        }
    }

    /** Owner, privileged review access, or same-department match on standalone submissions. */
    public boolean canView(String requestedBy, String uploadedBy,
                           String userDepartment, String submitterDepartment) {
        if (requestedBy != null && uploadedBy != null
                && requestedBy.trim().equalsIgnoreCase(uploadedBy.trim())) {
            return true;
        }
        if (isPrivilegedEvidenceAccess()) {
            return true;
        }
        return hasText(userDepartment) && hasText(submitterDepartment)
                && userDepartment.trim().equalsIgnoreCase(submitterDepartment.trim());
    }

    public void requireCanView(String requestedBy, String uploadedBy,
                               String userDepartment, String submitterDepartment) {
        if (!canView(requestedBy, uploadedBy, userDepartment, submitterDepartment)) {
            throw new AccessDeniedException("You do not have permission to view this evidence");
        }
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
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