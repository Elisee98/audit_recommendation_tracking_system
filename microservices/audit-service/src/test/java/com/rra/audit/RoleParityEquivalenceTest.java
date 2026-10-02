package com.rra.audit;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import com.rra.audit.model.Role;
import com.rra.audit.model.UserInfo;
import com.rra.audit.util.PermissionUtil;
import org.junit.jupiter.api.Test;

/**
 * Role-parity equivalence: locks the consumer service (audit-service) to the
 * monolith's ten-role vocabulary and the exact four-role department-scoped set,
 * mirroring auth-service's suite. Also proves department export/visibility
 * semantics match the report-service ReportAccessPolicy, so a JWT issued by
 * auth-service is interpreted identically everywhere.
 */
class RoleParityEquivalenceTest {

    static final Set<String> CANONICAL_ROLES = Set.of(
            "INTERNAL_AUDITOR", "QMS_AUDITOR", "DIRECTOR_IA", "TEAM_LEADER_QMS",
            "DEPARTMENTAL_STAFF", "DIRECTOR", "ASSISTANT_COMMISSIONER",
            "COMMISSIONER", "COMMISSIONER_GENERAL", "ADMIN");

    static final Set<Role> DEPARTMENT_SCOPED_ROLES = Set.of(
            Role.DEPARTMENTAL_STAFF, Role.DIRECTOR,
            Role.ASSISTANT_COMMISSIONER, Role.COMMISSIONER);

    private static UserInfo user(Role role) {
        UserInfo user = new UserInfo();
        user.setRole(role);
        return user;
    }

    @Test
    void roleEnumMatchesMonolithVocabulary() {
        Set<String> declared = Stream.of(Role.values())
                .map(Enum::name)
                .collect(Collectors.toSet());
        assertThat(declared).isEqualTo(CANONICAL_ROLES);
    }

    @Test
    void departmentScopedRolesMatchMonolithExactly() {
        for (Role role : Role.values()) {
            assertThat(PermissionUtil.isDepartmentScopedUser(user(role)))
                    .as("department-scoped flag for %s", role)
                    .isEqualTo(DEPARTMENT_SCOPED_ROLES.contains(role));
        }
    }

    @Test
    void departmentExportParityWithReportPolicy() {
        UserInfo scoped = user(Role.DEPARTMENTAL_STAFF);
        scoped.setDepartment("Revenue");

        assertThat(PermissionUtil.canExportDepartment(scoped, "Revenue")).isTrue();
        assertThat(PermissionUtil.canExportDepartment(scoped, "Customs")).isFalse();
        assertThat(PermissionUtil.canExportDepartment(scoped, null)).isTrue();
        assertThat(PermissionUtil.canExportDepartment(scoped, "  ")).isTrue();

        UserInfo auditor = user(Role.INTERNAL_AUDITOR);
        assertThat(PermissionUtil.canExportDepartment(auditor, "Customs")).isTrue();
    }

    @Test
    void leadershipRolesAreDepartmentScopedLikeStaff() {
        for (Role role : DEPARTMENT_SCOPED_ROLES) {
            UserInfo leader = user(role);
            leader.setDepartment("Revenue");
            assertThat(PermissionUtil.canExportDepartment(leader, "Revenue")).isTrue();
            assertThat(PermissionUtil.canExportDepartment(leader, "Customs")).isFalse();
        }
    }
}