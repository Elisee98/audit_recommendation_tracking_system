package com.rra.auth.repository;

import java.util.List;
import java.util.Optional;

import com.rra.auth.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByEmail(String email);

    Optional<User> findByEmailIgnoreCase(String email);

    Optional<User> findByUserId(String userId);

    boolean existsByEmail(String email);

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByUserId(String userId);

    @Query("SELECT u FROM User u WHERE LOWER(u.department) = LOWER(:department) AND u.role = :role")
    List<User> findByDepartmentAndRoleIgnoreCase(@Param("department") String department,
                                                 @Param("role") User.Role role);

    List<User> findByRole(User.Role role);

    List<User> findByRoleAndSignupApprovalDelegatedTrue(User.Role role);

    @Query("SELECT u FROM User u WHERE u.role = :role AND u.isDeleted = false")
    List<User> findByActiveRole(@Param("role") User.Role role);

    @Query("SELECT u FROM User u WHERE LOWER(u.department) = LOWER(:department) AND u.isDeleted = false")
    List<User> findByActiveDepartment(@Param("department") String department);

    @Query("SELECT u FROM User u WHERE LOWER(u.department) = LOWER(:department) AND u.role = :role AND u.isDeleted = false")
    List<User> findActiveByDepartmentAndRole(@Param("department") String department,
                                             @Param("role") User.Role role);

    @Query("SELECT u FROM User u WHERE u.role IN :roles AND (u.isDeleted = false OR u.isDeleted IS NULL)")
    List<User> findActiveByRoles(@Param("roles") List<User.Role> roles);
}
