package com.rra.auth.service;

import java.security.SecureRandom;
import java.util.List;
import java.util.stream.Collectors;

import com.rra.auth.audit.AuditLogger;
import com.rra.auth.client.NotificationClient;
import com.rra.auth.dto.AuditorOptionResponse;
import com.rra.auth.dto.CreateUserRequest;
import com.rra.auth.dto.SignupRequestResponse;
import com.rra.auth.dto.UserResponse;
import com.rra.auth.dto.UserUpdateRequest;
import com.rra.auth.exception.ResourceNotFoundException;
import com.rra.auth.model.SignupRequest;
import com.rra.auth.model.SignupRequestStatus;
import com.rra.auth.model.User;
import com.rra.auth.repository.SignupRequestRepository;
import com.rra.auth.repository.UserRepository;
import com.rra.auth.util.PermissionUtil;
import com.rra.auth.util.RoleDepartmentPolicy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Administrative user management, signup-request approval and ADMIN-delegated
 * backup approving. Ported from the monolith {@code UserManagementService} with
 * identical permission messages, guards and audit entries.
 */
@Service
public class UserManagementService {

    private static final int MAX_DELEGATED_APPROVERS_PER_TRACK = 2;
    private static final Logger log = LoggerFactory.getLogger(UserManagementService.class);

    private static final String TEMP_PASSWORD_CHARS =
            "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789";

    private final UserRepository userRepository;
    private final SignupRequestRepository signupRequestRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;
    private final NotificationClient notificationClient;
    private final CurrentUserContext currentUserContext;
    private final AuditLogger auditLogger;

    public UserManagementService(UserRepository userRepository,
                                 SignupRequestRepository signupRequestRepository,
                                 PasswordEncoder passwordEncoder,
                                 EmailService emailService,
                                 NotificationClient notificationClient,
                                 CurrentUserContext currentUserContext,
                                 AuditLogger auditLogger) {
        this.userRepository = userRepository;
        this.signupRequestRepository = signupRequestRepository;
        this.passwordEncoder = passwordEncoder;
        this.emailService = emailService;
        this.notificationClient = notificationClient;
        this.currentUserContext = currentUserContext;
        this.auditLogger = auditLogger;
    }

    @Transactional(readOnly = true)
    public List<UserResponse> getAllUsers(User requester) {
        if (!PermissionUtil.canManageUsers(requester)) {
            throw new IllegalArgumentException("Only ADMIN, Director IA, or Team Leader QMS can view all users");
        }
        return userRepository.findAll().stream().map(this::toResponse).collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<UserResponse> getUsersByRole(String roleName, User requester) {
        if (requester == null) {
            throw new IllegalArgumentException("Not authenticated");
        }
        User.Role role;
        try {
            role = User.Role.valueOf(roleName.toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Invalid role: " + roleName);
        }
        return userRepository.findByActiveRole(role).stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    /** Roles that can carry out an audit, grouped by the requester's audit track. */
    private static final List<User.Role> IA_AUDIT_TEAM_ROLES = List.of(User.Role.INTERNAL_AUDITOR);
    private static final List<User.Role> QMS_AUDIT_TEAM_ROLES = List.of(
            User.Role.QMS_AUDITOR);

    /** Active audit-team members; the Internal Audit Director is excluded. */
    @Transactional(readOnly = true)
    public List<AuditorOptionResponse> getAuditorOptions(User requester) {
        if (requester == null) {
            throw new IllegalArgumentException("Not authenticated");
        }
        List<User.Role> allowedRoles = switch (requester.getRole()) {
            case INTERNAL_AUDITOR, DIRECTOR_IA -> IA_AUDIT_TEAM_ROLES;
            case QMS_AUDITOR, TEAM_LEADER_QMS -> QMS_AUDIT_TEAM_ROLES;
            case ADMIN -> List.of(User.Role.INTERNAL_AUDITOR, User.Role.QMS_AUDITOR);
            default -> List.of();
        };
        if (allowedRoles.isEmpty()) {
            return List.of();
        }
        List<User> members = userRepository.findActiveByRoles(allowedRoles);
        if (members.isEmpty()) {
            log.warn("No active audit-team users found for requester role {} and picker roles {}",
                    requester.getRole(), allowedRoles);
        }
        return members.stream()
                .map(u -> new AuditorOptionResponse(
                        u.getId(), u.getUserId(), u.getEmail(), u.getFullName(),
                        u.getRole() != null ? u.getRole().name() : null,
                        u.getDepartment(), u.getSubUnit()))
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<UserResponse> getUsersByDepartment(String department, User requester) {
        if (requester == null) {
            throw new IllegalArgumentException("Not authenticated");
        }
        if (department == null || department.isBlank()) {
            return List.of();
        }
        boolean sameDepartment = requester.getDepartment() != null
                && requester.getDepartment().trim().equalsIgnoreCase(department.trim());
        if (!PermissionUtil.canManageUsers(requester) && !sameDepartment) {
            throw new IllegalArgumentException("You do not have permission to view users outside your department");
        }
        return userRepository.findByActiveDepartment(department).stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public UserResponse getUserById(Long id, User requester) {
        User target = requireUser(id);
        if (!PermissionUtil.canManageUsers(requester) && !requester.getId().equals(id)) {
            throw new IllegalArgumentException("You do not have permission to view this user");
        }
        return toResponse(target);
    }

    @Transactional(readOnly = true)
    public UserResponse getUserByEmail(String email, User requester) {
        User target = currentUserContext.requireUser(email);
        if (!PermissionUtil.canManageUsers(requester) && !requester.getEmail().equals(email)) {
            throw new IllegalArgumentException("You do not have permission to view this user");
        }
        return toResponse(target);
    }

    /**
     * Service-to-service email lookup used by dependent services (e.g. the
     * audit-service resolving auditees during director assignment). Mirrors the
     * monolith's in-process user table reads; the requester-scope checks that
     * guard the caller-facing endpoint intentionally do not apply here.
     */
    @Transactional(readOnly = true)
    public UserResponse getUserByEmailForService(String email) {
        if (email == null || email.isBlank()) {
            throw new ResourceNotFoundException("User not found: " + email);
        }
        String normalized = email.trim();
        // Case-insensitive first (DB collation may be case-sensitive), then
        // exact, then a soft-deleted-aware diagnostic so operators can tell
        // "wrong database / stale deploy" apart from "truly missing".
        User target = userRepository.findByEmailIgnoreCase(normalized)
                .or(() -> userRepository.findByEmail(normalized))
                .or(() -> userRepository.findByEmailIgnoreCase(normalized.toLowerCase()))
                .orElseThrow(() -> new ResourceNotFoundException(
                        "User not found: " + normalized
                                + " (checked case-insensitively; verify the auth_db the service is pointed at)"));
        return toResponse(target);
    }

    @Transactional(readOnly = true)
    public UserResponse me(User currentUser) {
        if (currentUser == null) {
            throw new IllegalArgumentException("Not authenticated");
        }
        return toResponse(currentUser);
    }

    @Transactional
    public UserResponse createUser(CreateUserRequest request, User admin) {
        if (admin.getRole() != User.Role.ADMIN) {
            throw new IllegalArgumentException("Only ADMIN can create user accounts");
        }
        if (userRepository.existsByEmailIgnoreCase(
                request.getEmail() == null ? "" : request.getEmail().trim())) {
            throw new IllegalArgumentException("Email already exists");
        }
        if (userRepository.existsByUserId(request.getUserId())) {
            throw new IllegalArgumentException("User ID already exists");
        }

        User.Role role;
        try {
            role = User.Role.valueOf(request.getRole().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Invalid role: " + request.getRole());
        }
        RoleDepartmentPolicy.validateAssignment(request.getDepartment(), role);
        RoleDepartmentPolicy.validateDirectorLocation(
                request.getDepartment(), request.getDivision(), request.getSubUnit(), role);

        boolean adminSetPassword = request.getPassword() != null && !request.getPassword().isBlank();
        String password = adminSetPassword ? request.getPassword() : generateTempPassword();

        User user = new User();
        user.setUserId(request.getUserId());
        user.setFullName(request.getFullName().trim());
        user.setEmail(request.getEmail());
        user.setPhone(request.getPhone());
        user.setPassword(passwordEncoder.encode(password));
        user.setDepartment(request.getDepartment());
        user.setDivision(request.getDivision());
        user.setSubUnit(requiresNoUnit(role) ? null : request.getSubUnit());
        user.setRole(role);
        user.setIsTempPassword(true);
        user.setOtpEnabled(false);
        user.setIsDeleted(false);
        userRepository.save(user);

        if (!adminSetPassword) {
            try {
                emailService.sendTempPasswordEmail(user.getEmail(), password);
            } catch (Exception e) {
                log.warn("Could not email temporary password to {}: {}", user.getEmail(), e.getMessage());
            }
        }

        String description = adminSetPassword
                ? "Created user account: %s (%s) with role %s and an administrator-set temporary password"
                : "Created user account: %s (%s) with role %s and a system-generated temporary password";
        auditLogger.record(admin, "USER_CREATED", "USER", String.valueOf(user.getId()),
                AuditLogger.OUTCOME_SUCCESS,
                String.format(description, user.getEmail(), user.getUserId(), role));

        return toResponse(user);
    }

    @Transactional
    public UserResponse updateUser(Long id, UserUpdateRequest request, User requester) {
        User user = requireUser(id);
        ensureAdminAccountIsManagedByAdmin(requester, user);

        if (!PermissionUtil.canManageUsers(requester) && !requester.getId().equals(id)) {
            throw new IllegalArgumentException("You do not have permission to update this user");
        }
        if (request.getRole() != null && !PermissionUtil.canManageUsers(requester)) {
            throw new IllegalArgumentException("You do not have permission to change user roles");
        }

        if (user.getRole() == User.Role.ADMIN) {
            if (request.getRole() != null && request.getRole() != User.Role.ADMIN) {
                throw new IllegalArgumentException("The bootstrap ADMIN role cannot be changed from user management");
            }
            if (request.getDepartment() != null && !request.getDepartment().isBlank()) {
                throw new IllegalArgumentException("The bootstrap ADMIN account cannot be assigned to a department");
            }
        } else {
            String effectiveDepartment = request.getDepartment() != null ? request.getDepartment() : user.getDepartment();
            User.Role effectiveRole = request.getRole() != null ? request.getRole() : user.getRole();
            RoleDepartmentPolicy.validateAssignment(effectiveDepartment, effectiveRole);
        }

        String oldEmail = user.getEmail();
        String oldUserId = user.getUserId();
        String oldDepartment = user.getDepartment();
        User.Role resultingRole = request.getRole() != null ? request.getRole() : user.getRole();
        boolean departmentChanged = request.getDepartment() != null
                && !request.getDepartment().equals(oldDepartment);
        String resultingUnit = request.getRole() == User.Role.DIRECTOR || departmentChanged
                ? request.getSubUnit()
                : (request.getSubUnit() != null ? request.getSubUnit() : user.getSubUnit());
        String resultingDepartment = request.getDepartment() != null ? request.getDepartment() : user.getDepartment();
        String resultingDivision = departmentChanged ? request.getDivision()
                : (request.getDivision() != null ? request.getDivision() : user.getDivision());
        RoleDepartmentPolicy.validateDirectorLocation(
                resultingDepartment, resultingDivision, resultingUnit, resultingRole);

        if (request.getUserId() != null) {
            userRepository.findByUserId(request.getUserId())
                    .filter(existing -> !existing.getId().equals(id))
                    .ifPresent(existing -> {
                        throw new IllegalArgumentException("User ID already exists");
                    });
            user.setUserId(request.getUserId());
        }
        if (request.getFullName() != null) {
            user.setFullName(request.getFullName().trim());
        }
        if (request.getEmail() != null) {
            userRepository.findByEmailIgnoreCase(request.getEmail().trim())
                    .or(() -> userRepository.findByEmail(request.getEmail()))
                    .filter(existing -> !existing.getId().equals(id))
                    .ifPresent(existing -> {
                        throw new IllegalArgumentException("Email already exists");
                    });
            user.setEmail(request.getEmail().trim());
        }
        if (request.getPhone() != null) {
            user.setPhone(request.getPhone());
        }
        if (request.getDepartment() != null) {
            user.setDepartment(request.getDepartment());
        }
        if (requiresNoUnit(resultingRole)) {
            user.setDivision(null);
            user.setSubUnit(null);
        } else if (resultingRole == User.Role.DIRECTOR) {
            if (departmentChanged) {
                user.setDivision(request.getDivision());
                user.setSubUnit(request.getSubUnit());
            } else {
                if (request.getDivision() != null) user.setDivision(request.getDivision());
                if (request.getSubUnit() != null) user.setSubUnit(request.getSubUnit());
            }
        } else {
            user.setDivision(null);
            if (request.getSubUnit() != null || request.getRole() != null) {
                user.setSubUnit(request.getSubUnit());
            }
        }

        if (request.getRole() != null && PermissionUtil.canManageUsers(requester)) {
            User.Role newRole = request.getRole();
            if (newRole == User.Role.ADMIN && user.getRole() != User.Role.ADMIN) {
                throw new IllegalArgumentException(
                        "ADMIN accounts cannot be assigned from user management; use the configured app.admin.* bootstrap instead");
            }
            if (newRole != user.getRole()) {
                auditLogger.recordChange(requester, "USER_UPDATED", "USER", String.valueOf(user.getId()),
                        "role", user.getRole().name(), newRole.name(),
                        String.format("Changed role from %s to %s", user.getRole(), newRole));
                user.setRole(newRole);
            }
        }

        if (request.getPassword() != null && !request.getPassword().isBlank()) {
            user.setPassword(passwordEncoder.encode(request.getPassword()));
            auditLogger.recordChange(requester, "PASSWORD_CHANGED", "USER", String.valueOf(user.getId()),
                    "password", "***", "***", "Password changed by administrator");
        }

        if (request.getEmail() != null && !request.getEmail().equals(oldEmail)) {
            auditLogger.recordChange(requester, "USER_UPDATED", "USER", String.valueOf(user.getId()),
                    "email", oldEmail, user.getEmail(),
                    String.format("Changed email from %s to %s", oldEmail, user.getEmail()));
        }
        if (request.getDepartment() != null && !request.getDepartment().isBlank()
                && !request.getDepartment().equals(oldDepartment)) {
            auditLogger.recordChange(requester, "USER_UPDATED", "USER", String.valueOf(user.getId()),
                    "department", oldDepartment, user.getDepartment(),
                    String.format("Changed department from %s to %s", oldDepartment, user.getDepartment()));
        }
        if (request.getUserId() != null && !request.getUserId().equals(oldUserId)) {
            auditLogger.recordChange(requester, "USER_UPDATED", "USER", String.valueOf(user.getId()),
                    "userId", oldUserId, user.getUserId(),
                    String.format("Changed user ID from %s to %s", oldUserId, user.getUserId()));
        }

        userRepository.save(user);
        return toResponse(user);
    }

    @Transactional
    public void deleteUser(Long id, User requester) {
        if (!PermissionUtil.canManageUsers(requester)) {
            throw new IllegalArgumentException("Only authorized user managers can delete users");
        }
        if (requester.getId().equals(id)) {
            throw new IllegalArgumentException("You cannot delete your own account");
        }
        User user = requireUser(id);
        ensureAdminAccountIsManagedByAdmin(requester, user);
        if (user.getRole() == User.Role.ADMIN) {
            throw new IllegalArgumentException("ADMIN accounts cannot be deleted; disable them instead");
        }

        auditLogger.record(requester, "USER_DELETED", "USER", String.valueOf(user.getId()),
                AuditLogger.OUTCOME_SUCCESS,
                String.format("Deleted user account: %s (%s)", user.getEmail(), user.getUserId()));
        user.setIsDeleted(true);
        userRepository.save(user);
    }

    @Transactional
    public void activateUser(Long id, User requester) {
        if (!PermissionUtil.canManageUsers(requester)) {
            throw new IllegalArgumentException("Only authorized user managers can activate users");
        }
        User user = requireUser(id);
        ensureAdminAccountIsManagedByAdmin(requester, user);
        if (!Boolean.TRUE.equals(user.getIsDeleted())) {
            throw new IllegalArgumentException("User account is already active");
        }
        user.setIsDeleted(false);
        userRepository.save(user);
        auditLogger.record(requester, "USER_ACTIVATED", "USER", String.valueOf(user.getId()),
                AuditLogger.OUTCOME_SUCCESS,
                String.format("Re-enabled (activated) user account: %s (%s)", user.getEmail(), user.getUserId()));
    }

    /**
     * Admin password reset. Generates a temporary password, emails it, and
     * returns whether the email was actually delivered — a silent send failure
     * must not be reported to the administrator as a success.
     *
     * @return {@code true} when the temporary password email was sent
     */
    @Transactional
    public boolean resetPassword(Long id, String reason, User admin) {
        if (!PermissionUtil.canManageUsers(admin)) {
            throw new IllegalArgumentException("Only authorized user managers can reset passwords");
        }
        User user = requireUser(id);
        ensureAdminAccountIsManagedByAdmin(admin, user);

        String tempPassword = generateTempPassword();
        user.setPassword(passwordEncoder.encode(tempPassword));
        user.setIsTempPassword(true);
        userRepository.save(user);

        boolean emailSent = true;
        try {
            emailService.sendTempPasswordEmail(user.getEmail(), tempPassword);
        } catch (Exception e) {
            emailSent = false;
            log.warn("Could not email temporary password to {}: {}", user.getEmail(), e.getMessage());
        }

        String resetReason = reason != null ? reason : "Password reset by administrator";
        auditLogger.record(admin, "PASSWORD_RESET", "USER", String.valueOf(user.getId()),
                AuditLogger.OUTCOME_SUCCESS,
                String.format("Password reset for user %s (%s). Reason: %s",
                        user.getEmail(),
                        emailSent ? "temporary password emailed"
                                : "WARNING: temporary password email FAILED to send",
                        resetReason));
        return emailSent;
    }

    @Transactional(readOnly = true)
    public List<SignupRequestResponse> getPendingSignupRequests(User admin) {
        if (!PermissionUtil.canApproveSignups(admin) && !PermissionUtil.isDelegatedSignupApprover(admin)) {
            throw new IllegalArgumentException("Access denied: you are not authorized to view signup requests");
        }
        return signupRequestRepository.findByStatus(SignupRequestStatus.PENDING).stream()
                .filter(sr -> PermissionUtil.canApproveSignupRequest(admin, sr))
                .map(this::toSignupRequestResponse)
                .collect(Collectors.toList());
    }

    @Transactional
    public UserResponse approveSignupRequest(Long id, User admin) {
        SignupRequest request = signupRequestRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Signup request not found"));
        if (!PermissionUtil.canApproveSignupRequest(admin, request)) {
            throw new IllegalArgumentException("Access denied: you are not authorized to approve signup requests");
        }
        if (request.getStatus() != SignupRequestStatus.PENDING) {
            throw new IllegalArgumentException("Signup request has already been decided");
        }
        if (userRepository.existsByEmailIgnoreCase(
                request.getEmail() == null ? "" : request.getEmail().trim())) {
            throw new IllegalArgumentException("Email already exists in user accounts");
        }
        if (userRepository.existsByUserId(request.getUserId())) {
            throw new IllegalArgumentException("User ID already exists in user accounts");
        }

        User user = new User();
        user.setUserId(request.getUserId());
        user.setFullName(request.getFullName());
        user.setEmail(request.getEmail());
        user.setPhone(request.getPhone());
        user.setPassword(request.getPasswordHash());
        user.setDepartment(request.getDepartment());
        user.setDivision(requiresNoUnit(request.getRequestedRole()) ? null : request.getDivision());
        user.setSubUnit(requiresNoUnit(request.getRequestedRole()) ? null : request.getSubUnit());
        user.setRole(request.getRequestedRole());
        user.setOtpEnabled(false);
        user.setIsTempPassword(false);
        user.setIsDeleted(false);
        userRepository.save(user);

        request.setStatus(SignupRequestStatus.APPROVED);
        signupRequestRepository.save(request);

        auditLogger.record(admin, "SIGNUP_REQUEST_APPROVED", "SIGNUP_REQUEST", String.valueOf(request.getId()),
                AuditLogger.OUTCOME_SUCCESS,
                String.format("Approved signup request for %s (%s) with role %s",
                        request.getEmail(), request.getUserId(), request.getRequestedRole()));

        notificationClient.notifyApplicantOfApproval(request);
        return toResponse(user);
    }

    @Transactional
    public void rejectSignupRequest(Long id, String reason, User admin) {
        SignupRequest request = signupRequestRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Signup request not found"));
        if (!PermissionUtil.canApproveSignupRequest(admin, request)) {
            throw new IllegalArgumentException("Access denied: you are not authorized to reject signup requests");
        }
        if (request.getStatus() != SignupRequestStatus.PENDING) {
            throw new IllegalArgumentException("Signup request has already been decided");
        }

        request.setStatus(SignupRequestStatus.REJECTED);
        request.setRejectionReason(reason);
        signupRequestRepository.save(request);

        auditLogger.record(admin, "SIGNUP_REQUEST_REJECTED", "SIGNUP_REQUEST", String.valueOf(request.getId()),
                AuditLogger.OUTCOME_SUCCESS,
                String.format("Rejected signup request for %s (%s). Reason: %s",
                        request.getEmail(), request.getUserId(), reason));

        notificationClient.notifyApplicantOfRejection(request, reason);
    }

    @Transactional
    public UserResponse delegateSignupApproval(Long id, User admin) {
        if (!PermissionUtil.canManageUsers(admin)) {
            throw new IllegalArgumentException(
                    "Access denied: only administrators, Director IA, and Team Leader QMS can assign signup approval delegation");
        }
        User target = requireUser(id);
        String targetTrack = PermissionUtil.delegationTrack(target.getRole());
        if (targetTrack == null) {
            throw new IllegalArgumentException(
                    "Signup approval delegation can only be granted to INTERNAL_AUDITOR (AUDIT track) or QMS_AUDITOR (QMS track) users");
        }
        String adminTrack = PermissionUtil.signupApprovalTrack(admin.getRole());
        if (adminTrack != null && !adminTrack.equals(targetTrack)) {
            throw new IllegalArgumentException(String.format(
                    "Track mismatch: %s can only delegate %s-track approvers", admin.getRole(), adminTrack));
        }
        if (Boolean.TRUE.equals(target.getSignupApprovalDelegated())) {
            return toResponse(target);
        }

        int delegatedCount = userRepository.findByRoleAndSignupApprovalDelegatedTrue(target.getRole()).size();
        if (delegatedCount >= MAX_DELEGATED_APPROVERS_PER_TRACK) {
            throw new IllegalArgumentException("Maximum of 2 delegated signup approvers reached for the " + targetTrack + " track");
        }

        target.setSignupApprovalDelegated(true);
        userRepository.save(target);

        auditLogger.recordChange(admin, "SIGNUP_APPROVAL_DELEGATED", "USER", String.valueOf(target.getId()),
                "signupApprovalDelegated", "false", "true",
                String.format("Delegated signup approval to %s (%s) as backup approver for the %s track",
                        target.getEmail(), target.getUserId(), targetTrack));
        return toResponse(target);
    }

    @Transactional
    public UserResponse removeSignupApprovalDelegation(Long id, User admin) {
        if (!PermissionUtil.canManageUsers(admin)) {
            throw new IllegalArgumentException(
                    "Access denied: only administrators, Director IA, and Team Leader QMS can remove signup approval delegation");
        }
        User target = requireUser(id);
        if (!Boolean.TRUE.equals(target.getSignupApprovalDelegated())) {
            return toResponse(target);
        }

        target.setSignupApprovalDelegated(false);
        userRepository.save(target);

        auditLogger.recordChange(admin, "SIGNUP_APPROVAL_DELEGATION_REMOVED", "USER", String.valueOf(target.getId()),
                "signupApprovalDelegated", "true", "false",
                String.format("Removed signup approval delegation from %s (%s)",
                        target.getEmail(), target.getUserId()));
        return toResponse(target);
    }

    private void ensureAdminAccountIsManagedByAdmin(User requester, User target) {
        if (target.getRole() == User.Role.ADMIN && requester.getRole() != User.Role.ADMIN) {
            throw new IllegalArgumentException("Only ADMIN can manage an ADMIN account");
        }
    }

    private User requireUser(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + id));
    }

    private String generateTempPassword() {
        SecureRandom random = new SecureRandom();
        StringBuilder sb = new StringBuilder(8);
        for (int i = 0; i < 8; i++) {
            sb.append(TEMP_PASSWORD_CHARS.charAt(random.nextInt(TEMP_PASSWORD_CHARS.length())));
        }
        return sb.toString();
    }

    private UserResponse toResponse(User user) {
        return new UserResponse(user.getId(), user.getUserId(), user.getEmail(), user.getFullName(), user.getPhone(),
                user.getDepartment(), user.getDivision(), user.getSubUnit(),
                user.getRole() == null ? null : user.getRole().name(),
                user.getCreatedAt(), user.getUpdatedAt(),
                Boolean.TRUE.equals(user.getIsDeleted()),
                Boolean.TRUE.equals(user.getSignupApprovalDelegated()));
    }

    private boolean requiresNoUnit(User.Role role) {
        return role == User.Role.DEPARTMENTAL_STAFF
                || role == User.Role.ASSISTANT_COMMISSIONER || role == User.Role.COMMISSIONER
                || role == User.Role.COMMISSIONER_GENERAL;
    }

    private SignupRequestResponse toSignupRequestResponse(SignupRequest request) {
        return new SignupRequestResponse(request.getId(), request.getUserId(), request.getFullName(), request.getEmail(),
                request.getPhone(), request.getDepartment(), request.getDivision(),
                request.getRequestedRole() == null ? null : request.getRequestedRole().name(),
                request.getStatus() == null ? null : request.getStatus().name(),
                request.getRejectionReason(), request.getCreatedAt());
    }
}
