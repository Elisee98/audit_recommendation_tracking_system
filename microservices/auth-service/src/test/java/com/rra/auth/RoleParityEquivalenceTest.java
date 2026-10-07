package com.rra.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import com.rra.auth.model.User;
import com.rra.auth.model.SignupRequest;
import com.rra.auth.util.PermissionUtil;
import com.rra.auth.util.RoleDepartmentPolicy;
import org.junit.jupiter.api.Test;

/**
 * Role-parity equivalence: locks the identity service (auth-service) to the
 * monolith's ten-role vocabulary and the exact four-role department-scoped set.
 * The audit-service carries the mirrored suite; if one service drifts from the
 * canonical set, its own suite fails — keeping JWT role/department interpretation
 * consistent across the platform without a shared policy JAR.
 */
class RoleParityEquivalenceTest {

    static final Set<String> CANONICAL_ROLES = Set.of(
            "INTERNAL_AUDITOR", "QMS_AUDITOR", "DIRECTOR_IA", "TEAM_LEADER_QMS",
            "DEPARTMENTAL_STAFF", "DIRECTOR", "ASSISTANT_COMMISSIONER",
            "COMMISSIONER", "COMMISSIONER_GENERAL", "ADMIN");

    static final Set<User.Role> DEPARTMENT_SCOPED_ROLES = Set.of(
            User.Role.DEPARTMENTAL_STAFF, User.Role.DIRECTOR,
            User.Role.ASSISTANT_COMMISSIONER, User.Role.COMMISSIONER);

    private static User user(User.Role role) {
        User user = new User();
        user.setRole(role);
        return user;
    }

    @Test
    void roleEnumMatchesMonolithVocabulary() {
        Set<String> declared = Stream.of(User.Role.values())
                .map(Enum::name)
                .collect(Collectors.toSet());
        assertThat(declared).isEqualTo(CANONICAL_ROLES);
    }

    @Test
    void departmentScopedRolesMatchMonolithExactly() {
        for (User.Role role : User.Role.values()) {
            assertThat(PermissionUtil.isDepartmentScopedUser(user(role)))
                    .as("department-scoped flag for %s", role)
                    .isEqualTo(DEPARTMENT_SCOPED_ROLES.contains(role));
        }
    }

    @Test
    void departmentScopedUserRequiresDepartmentForScopedUse() {
        assertThat(PermissionUtil.isDepartmentScopedUser(user(User.Role.DEPARTMENTAL_STAFF))).isTrue();
        assertThat(PermissionUtil.isDepartmentScopedUser(user(User.Role.ADMIN))).isFalse();
        assertThat(PermissionUtil.isDepartmentScopedUser(user(User.Role.INTERNAL_AUDITOR))).isFalse();
        assertThat(PermissionUtil.isDepartmentScopedUser(user(User.Role.COMMISSIONER_GENERAL))).isFalse();
    }

    @Test
    void internalAuditDirectorCanApproveInternalAuditorAndFocalStaffRequests() {
        User director = user(User.Role.DIRECTOR_IA);
        SignupRequest auditorRequest = signup(User.Role.INTERNAL_AUDITOR);
        SignupRequest focalStaffRequest = signup(User.Role.DEPARTMENTAL_STAFF);

        assertThat(PermissionUtil.canApproveSignupRequest(director, auditorRequest)).isTrue();
        assertThat(PermissionUtil.canApproveSignupRequest(director, focalStaffRequest)).isTrue();
        assertThat(PermissionUtil.canApproveSignupRequest(director, signup(User.Role.QMS_AUDITOR))).isFalse();
    }

    @Test
    void qmsTeamLeaderCanApproveOnlyQmsTrackRequests() {
        User teamLeader = user(User.Role.TEAM_LEADER_QMS);

        assertThat(PermissionUtil.canApproveSignupRequest(teamLeader, signup(User.Role.QMS_AUDITOR))).isTrue();
        assertThat(PermissionUtil.canApproveSignupRequest(teamLeader, signup(User.Role.INTERNAL_AUDITOR))).isFalse();
        assertThat(PermissionUtil.canApproveSignupRequest(teamLeader, signup(User.Role.DEPARTMENTAL_STAFF))).isFalse();
    }

    @Test
    void delegatedInternalAuditorCanApproveOnlyAuditTrackRequests() {
        User auditor = user(User.Role.INTERNAL_AUDITOR);
        auditor.setSignupApprovalDelegated(true);

        assertThat(PermissionUtil.canApproveSignupRequest(auditor, signup(User.Role.INTERNAL_AUDITOR))).isTrue();
        assertThat(PermissionUtil.canApproveSignupRequest(auditor, signup(User.Role.DEPARTMENTAL_STAFF))).isTrue();
        assertThat(PermissionUtil.canApproveSignupRequest(auditor, signup(User.Role.QMS_AUDITOR))).isFalse();
    }

    @Test
    void departmentDirectorMustHaveAUnitAndADivisionWhenTheDepartmentHasDivisions() {
        assertThatThrownBy(() -> RoleDepartmentPolicy.validateDirectorLocation(
                "Finance Department (FIND)", null, "Treasury and Non-Treasury Revenue Accounting Unit",
                User.Role.DIRECTOR))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("division is required");
        assertThatThrownBy(() -> RoleDepartmentPolicy.validateDirectorLocation(
                "Finance Department (FIND)", "Revenue Accounting Division (RAD)", null,
                User.Role.DIRECTOR))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("assigned to a unit");
        assertThatCode(() -> RoleDepartmentPolicy.validateDirectorLocation(
                "Finance Department (FIND)", "Revenue Accounting Division (RAD)",
                "Treasury and Non-Treasury Revenue Accounting Unit", User.Role.DIRECTOR))
                .doesNotThrowAnyException();
        assertThatCode(() -> RoleDepartmentPolicy.validateDirectorLocation(
                "Provincial Health Department", null, "Health Planning Unit", User.Role.DIRECTOR))
                .doesNotThrowAnyException();
    }

    private static SignupRequest signup(User.Role requestedRole) {
        SignupRequest request = new SignupRequest();
        request.setRequestedRole(requestedRole);
        return request;
    }
}
