package com.rra.auth;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import com.rra.auth.model.User;
import com.rra.auth.util.PermissionUtil;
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
}