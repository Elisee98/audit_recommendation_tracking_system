package com.rra.auth.util;

import java.util.Set;

import com.rra.auth.model.User;

/**
 * Validates admissible department/role pairings. Ported from the monolith
 * {@code RoleDepartmentPolicy}; unit scoping for the audit service is separate.
 */
public final class RoleDepartmentPolicy {

    public static final String COMMISSIONER_GENERAL_DEPARTMENT = "Commissioner General Office (CG Office)";
    public static final String INTERNAL_AUDIT_DEPARTMENT = "Internal audit and Integrity Department (IAID)";

    public static final Set<User.Role> INTERNAL_AUDIT_ROLES = Set.of(
            User.Role.INTERNAL_AUDITOR, User.Role.QMS_AUDITOR, User.Role.DIRECTOR_IA,
            User.Role.TEAM_LEADER_QMS, User.Role.DEPARTMENTAL_STAFF);

    public static final Set<User.Role> DEPARTMENTAL_LEADERSHIP_ROLES = Set.of(
            User.Role.DIRECTOR, User.Role.ASSISTANT_COMMISSIONER, User.Role.COMMISSIONER);

    private static final Set<String> DEPARTMENTS_WITH_DIVISIONS = Set.of(
            "Finance Department (FIND)",
            "Strategy and Risk Analysis Department (SRAD)",
            "Customs Services Department (CSD)",
            "Domestic Taxes Department (DTD)");

    private RoleDepartmentPolicy() {
    }

    public static void validateAssignment(String department, User.Role role) {
        if (department == null || department.isBlank()) {
            throw new IllegalArgumentException("Department is required");
        }
        if (role == null) {
            throw new IllegalArgumentException("Role is required");
        }
        if (role == User.Role.ADMIN) {
            throw new IllegalArgumentException(
                    "ADMIN accounts cannot be assigned from user management; use the configured app.admin.* bootstrap instead");
        }
        if (department.equalsIgnoreCase(INTERNAL_AUDIT_DEPARTMENT)) {
            if (!INTERNAL_AUDIT_ROLES.contains(role)) {
                throw new IllegalArgumentException(
                        "The selected role is not available for the Internal Audit and Integrity Department");
            }
            return;
        }
        if (department.equalsIgnoreCase(COMMISSIONER_GENERAL_DEPARTMENT)) {
            if (role != User.Role.COMMISSIONER_GENERAL) {
                throw new IllegalArgumentException(
                        "Commissioner General Office users must have the COMMISSIONER_GENERAL role");
            }
            return;
        }
        if (role != User.Role.DEPARTMENTAL_STAFF && !DEPARTMENTAL_LEADERSHIP_ROLES.contains(role)) {
            throw new IllegalArgumentException(
                    "Users outside Internal Audit and Integrity must have the DEPARTMENTAL_STAFF or a departmental leadership role");
        }
    }

    public static void validateDirectorLocation(String department, String division, String unit, User.Role role) {
        if (role != User.Role.DIRECTOR) {
            return;
        }
        if (unit == null || unit.isBlank()) {
            throw new IllegalArgumentException("A department director must be assigned to a unit");
        }
        boolean hasDivisions = DEPARTMENTS_WITH_DIVISIONS.stream()
                .anyMatch(name -> name.equalsIgnoreCase(department == null ? "" : department.trim()));
        if (hasDivisions && (division == null || division.isBlank())) {
            throw new IllegalArgumentException("A division is required for a director in this department");
        }
    }
}
