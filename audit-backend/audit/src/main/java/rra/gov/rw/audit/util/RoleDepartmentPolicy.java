package rra.gov.rw.audit.util;

import rra.gov.rw.audit.model.Role;

import java.util.EnumSet;
import java.util.Set;

/** Canonical role-to-department rules for administrator-managed user accounts. */
public final class RoleDepartmentPolicy {

    public static final String COMMISSIONER_GENERAL_DEPARTMENT =
            "Commissioner General Office (CG Office)";
    public static final String INTERNAL_AUDIT_DEPARTMENT =
            "Internal audit and Integrity Department (IAID)";

    private static final Set<Role> INTERNAL_AUDIT_ROLES = EnumSet.of(
            Role.INTERNAL_AUDITOR,
            Role.QMS_AUDITOR,
            Role.DIRECTOR_IA,
            Role.TEAM_LEADER_QMS,
            Role.DEPARTMENTAL_STAFF
    );

    private RoleDepartmentPolicy() {
    }

    public static void validateAssignment(String department, Role role) {
        if (department == null || department.isBlank()) {
            throw new RuntimeException("Department is required");
        }
        if (role == null) {
            throw new RuntimeException("Role is required");
        }
        if (role == Role.ADMIN) {
            throw new RuntimeException(
                    "ADMIN accounts cannot be assigned from user management; use the configured app.admin.* bootstrap instead");
        }

        String normalizedDepartment = department.trim();
        if (INTERNAL_AUDIT_DEPARTMENT.equalsIgnoreCase(normalizedDepartment)) {
            if (!INTERNAL_AUDIT_ROLES.contains(role)) {
                throw new RuntimeException("The selected role is not available for the Internal Audit and Integrity Department");
            }
            return;
        }

        if (COMMISSIONER_GENERAL_DEPARTMENT.equalsIgnoreCase(normalizedDepartment)) {
            if (role != Role.COMMISSIONER_GENERAL) {
                throw new RuntimeException("Commissioner General Office users must have the COMMISSIONER_GENERAL role");
            }
            return;
        }

        if (role != Role.DEPARTMENTAL_STAFF) {
            throw new RuntimeException("Users outside Internal Audit and Integrity must have the DEPARTMENTAL_STAFF role");
        }
    }
}
