package auca.ac.rw.audit.util;

import auca.ac.rw.audit.model.Role;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class RoleDepartmentPolicyTest {

    @Test
    void internalAuditAllowsAuditLeadershipAndDepartmentStaffRoles() {
        for (Role role : new Role[]{
                Role.INTERNAL_AUDITOR,
                Role.QMS_AUDITOR,
                Role.DIRECTOR_IA,
                Role.TEAM_LEADER_QMS,
                Role.DEPARTMENTAL_STAFF}) {
            assertDoesNotThrow(() -> RoleDepartmentPolicy.validateAssignment(
                    RoleDepartmentPolicy.INTERNAL_AUDIT_DEPARTMENT, role));
        }
    }

    @Test
    void internalAuditRejectsCommissionerGeneral() {
        assertThrows(RuntimeException.class, () -> RoleDepartmentPolicy.validateAssignment(
                RoleDepartmentPolicy.INTERNAL_AUDIT_DEPARTMENT, Role.COMMISSIONER_GENERAL));
    }

    @Test
    void commissionerGeneralOfficeAllowsOnlyCommissionerGeneral() {
        assertDoesNotThrow(() -> RoleDepartmentPolicy.validateAssignment(
                RoleDepartmentPolicy.COMMISSIONER_GENERAL_DEPARTMENT, Role.COMMISSIONER_GENERAL));
        assertThrows(RuntimeException.class, () -> RoleDepartmentPolicy.validateAssignment(
                RoleDepartmentPolicy.COMMISSIONER_GENERAL_DEPARTMENT, Role.DEPARTMENTAL_STAFF));
    }

    @Test
    void otherDepartmentsAllowOnlyDepartmentalStaff() {
        String department = "Domestic Taxes Department (DTD)";
        assertDoesNotThrow(() -> RoleDepartmentPolicy.validateAssignment(department, Role.DEPARTMENTAL_STAFF));
        assertThrows(RuntimeException.class,
                () -> RoleDepartmentPolicy.validateAssignment(department, Role.INTERNAL_AUDITOR));
    }

    @Test
    void adminAndMissingDepartmentAreRejected() {
        assertThrows(RuntimeException.class, () -> RoleDepartmentPolicy.validateAssignment(
                RoleDepartmentPolicy.INTERNAL_AUDIT_DEPARTMENT, Role.ADMIN));
        assertThrows(RuntimeException.class,
                () -> RoleDepartmentPolicy.validateAssignment("", Role.DEPARTMENTAL_STAFF));
    }
}
