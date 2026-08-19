package rra.gov.rw.audit.repository;

import rra.gov.rw.audit.model.Role;
import rra.gov.rw.audit.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByEmail(String email);

    Optional<User> findByEmailIgnoreCase(String email);
    Optional<User> findByUserId(String userId);
    boolean existsByEmail(String email);
    boolean existsByUserId(String userId);

    // Find all users belonging to a specific department
    List<User> findByDepartment(String department);

    // Find all users with a specific role
    List<User> findByRole(Role role);

    // Users explicitly delegated signup-approval by ADMIN (auditor backup approvers)
    List<User> findByRoleAndSignupApprovalDelegatedTrue(Role role);
}

