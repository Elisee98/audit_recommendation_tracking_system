package rra.gov.rw.audit.service;

import rra.gov.rw.audit.dto.CreateUserRequest;
import rra.gov.rw.audit.exception.BusinessRuleException;
import rra.gov.rw.audit.exception.ResourceNotFoundException;
import rra.gov.rw.audit.dto.PasswordResetRequest;
import rra.gov.rw.audit.dto.SignupRequestResponse;
import rra.gov.rw.audit.dto.UserResponse;
import rra.gov.rw.audit.dto.UserUpdateRequest;
import rra.gov.rw.audit.model.AdministrativeChangeLog;
import rra.gov.rw.audit.model.Role;
import rra.gov.rw.audit.model.SignupRequest;
import rra.gov.rw.audit.model.SignupRequestStatus;
import rra.gov.rw.audit.model.User;
import rra.gov.rw.audit.repository.AdministrativeChangeLogRepository;
import rra.gov.rw.audit.repository.SignupRequestRepository;
import rra.gov.rw.audit.repository.UserRepository;
import rra.gov.rw.audit.util.PermissionUtil;
import rra.gov.rw.audit.util.RoleDepartmentPolicy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class UserManagementService {
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AdministrativeChangeLogRepository adminChangeLogRepository;
    private final SignupRequestRepository signupRequestRepository;
    private final EmailService emailService;

    @Lazy
    @Autowired
    private NotificationService notificationService;
    
    @Transactional(readOnly = true)
    public List<UserResponse> getAllUsers(String userEmail) {
        User requester = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        
        if (!PermissionUtil.canManageUsers(requester)) {
            throw new BusinessRuleException("Only ADMIN, Director IA, or Team Leader QMS can view all users");
        }
        
        return userRepository.findAll().stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }
    
    @Transactional(readOnly = true)
    public UserResponse getUserById(Long id, String userEmail) {
        User requester = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + id));

        if (!PermissionUtil.canManageUsers(requester) && !requester.getId().equals(id)) {
            throw new BusinessRuleException("You do not have permission to view this user");
        }
        
        return mapToResponse(user);
    }
    
    @Transactional(readOnly = true)
    public UserResponse getUserByEmail(String email, String userEmail) {
        User requester = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        
        if (!PermissionUtil.canManageUsers(requester) && !requester.getEmail().equals(email)) {
            throw new BusinessRuleException("You do not have permission to view this user");
        }
        
        return mapToResponse(user);
    }
    
    @Transactional
    public UserResponse updateUser(Long id, UserUpdateRequest request, String userEmail) {
        User requester = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + id));

        ensureAdminAccountIsManagedByAdmin(requester, user);
        
        if (!PermissionUtil.canManageUsers(requester) && !requester.getId().equals(id)) {
            throw new BusinessRuleException("You do not have permission to update this user");
        }
        
        if (request.getRole() != null && !PermissionUtil.canManageUsers(requester)) {
            throw new BusinessRuleException("You do not have permission to change user roles");
        }

        if (user.getRole() == Role.ADMIN) {
            if (request.getRole() != null && request.getRole() != Role.ADMIN) {
                throw new BusinessRuleException("The bootstrap ADMIN role cannot be changed from user management");
            }
            if (request.getDepartment() != null && !request.getDepartment().isBlank()) {
                throw new BusinessRuleException("The bootstrap ADMIN account cannot be assigned to a department");
            }
        } else {
            String effectiveDepartment = request.getDepartment() != null
                    ? request.getDepartment()
                    : user.getDepartment();
            Role effectiveRole = request.getRole() != null
                    ? request.getRole()
                    : user.getRole();
            RoleDepartmentPolicy.validateAssignment(effectiveDepartment, effectiveRole);
        }
        
        // Update user fields
        if (request.getUserId() != null) {
            // Check if userId is already taken by another user
            userRepository.findByUserId(request.getUserId())
                    .ifPresent(existingUser -> {
                        if (!existingUser.getId().equals(id)) {
                            throw new BusinessRuleException("User ID already exists");
                        }
                    });
            user.setUserId(request.getUserId());
        }
        
        if (request.getEmail() != null) {
            // Check if email is already taken by another user
            userRepository.findByEmail(request.getEmail())
                    .ifPresent(existingUser -> {
                        if (!existingUser.getId().equals(id)) {
                            throw new BusinessRuleException("Email already exists");
                        }
                    });
            user.setEmail(request.getEmail());
        }
        
        if (request.getPhone() != null) {
            user.setPhone(request.getPhone());
        }
        
        if (request.getDepartment() != null) {
            user.setDepartment(request.getDepartment());
        }
        
        // Track changes for logging
        String oldRole = user.getRole() != null ? user.getRole().name() : null;
        String oldEmail = user.getEmail();
        String oldDepartment = user.getDepartment();
        String oldUserId = user.getUserId();
        
        if (request.getRole() != null && PermissionUtil.canManageUsers(requester)) {
            Role newRole = request.getRole();
            if (newRole == Role.ADMIN && user.getRole() != Role.ADMIN) {
                throw new BusinessRuleException("ADMIN accounts cannot be assigned from user management; use the configured app.admin.* bootstrap instead");
            }
            if (user.getRole() != newRole) {
                logAdminChange(
                        requester,
                        "USER_UPDATED",
                        "USER",
                        user.getId(),
                        user.getEmail(),
                        "role",
                        oldRole,
                        newRole.name(),
                        String.format("Changed role from %s to %s", oldRole, newRole.name())
                );
            }
            user.setRole(newRole);
        }
        
        if (request.getPassword() != null && !request.getPassword().isEmpty()) {
            user.setPassword(passwordEncoder.encode(request.getPassword()));
            logAdminChange(
                    requester,
                    "PASSWORD_CHANGED",
                    "USER",
                    user.getId(),
                    user.getEmail(),
                    "password",
                    "***",
                    "***",
                    "Password changed by administrator"
            );
        }
        
        // Log other field changes
        if (request.getEmail() != null && !request.getEmail().equals(oldEmail)) {
            logAdminChange(
                    requester,
                    "USER_UPDATED",
                    "USER",
                    user.getId(),
                    oldEmail,
                    "email",
                    oldEmail,
                    request.getEmail(),
                    String.format("Changed email from %s to %s", oldEmail, request.getEmail())
            );
        }
        
        if (request.getDepartment() != null && !request.getDepartment().equals(oldDepartment)) {
            logAdminChange(
                    requester,
                    "USER_UPDATED",
                    "USER",
                    user.getId(),
                    user.getEmail(),
                    "department",
                    oldDepartment,
                    request.getDepartment(),
                    String.format("Changed department from %s to %s", oldDepartment, request.getDepartment())
            );
        }
        
        if (request.getUserId() != null && !request.getUserId().equals(oldUserId)) {
            logAdminChange(
                    requester,
                    "USER_UPDATED",
                    "USER",
                    user.getId(),
                    user.getEmail(),
                    "userId",
                    oldUserId,
                    request.getUserId(),
                    String.format("Changed user ID from %s to %s", oldUserId, request.getUserId())
            );
        }
        
        user = userRepository.save(user);
        return mapToResponse(user);
    }
    
    @Transactional
    public UserResponse createUser(CreateUserRequest request, String adminEmail) {
        User admin = userRepository.findByEmail(adminEmail)
                .orElseThrow(() -> new ResourceNotFoundException("Admin user not found"));
        
        if (admin.getRole() != Role.ADMIN) {
            throw new BusinessRuleException("Only ADMIN can create user accounts");
        }
        
        // Check if email already exists
        if (userRepository.existsByEmail(request.getEmail())) {
            throw new BusinessRuleException("Email already exists");
        }
        
        // Check if userId already exists
        if (userRepository.existsByUserId(request.getUserId())) {
            throw new BusinessRuleException("User ID already exists");
        }
        
        // Validate role
        Role role;
        try {
            role = Role.valueOf(request.getRole().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new BusinessRuleException("Invalid role: " + request.getRole());
        }
        RoleDepartmentPolicy.validateAssignment(request.getDepartment(), role);

        // Every administrator-created account must replace its initial password on first
        // login. When no password is supplied, generate one and deliver it by email.
        boolean adminSetPassword = request.getPassword() != null && !request.getPassword().isBlank();
        String password = adminSetPassword ? request.getPassword() : generateTempPassword();

        User user = new User();
        user.setUserId(request.getUserId());
        user.setEmail(request.getEmail());
        user.setPhone(request.getPhone());
        user.setPassword(passwordEncoder.encode(password));
        user.setDepartment(request.getDepartment());
        user.setRole(role);
        user.setIsTempPassword(true);
        user.setOtpEnabled(false);

        user = userRepository.save(user);

        if (!adminSetPassword) {
            try {
                emailService.sendTempPasswordEmail(user.getEmail(), password);
            } catch (Exception e) {
                log.warn("Could not email temporary password to {}: {}", user.getEmail(), e.getMessage());
            }
        }

        // Log administrative change
        logAdminChange(
                admin,
                "USER_CREATED",
                "USER",
                user.getId(),
                user.getEmail(),
                null,
                null,
                null,
                adminSetPassword
                        ? String.format("Created user account: %s (%s) with role %s and an administrator-set temporary password", user.getEmail(), user.getUserId(), role)
                        : String.format("Created user account: %s (%s) with role %s and a system-generated temporary password", user.getEmail(), user.getUserId(), role)
        );

        return mapToResponse(user);
    }
    
    @Transactional
    public void resetPassword(Long userId, PasswordResetRequest request, String adminEmail) {
        User admin = userRepository.findByEmail(adminEmail)
                .orElseThrow(() -> new ResourceNotFoundException("Admin user not found"));
        
        if (!PermissionUtil.canManageUsers(admin)) {
            throw new BusinessRuleException("Only authorized user managers can reset passwords");
        }
        
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + userId));

        ensureAdminAccountIsManagedByAdmin(admin, user);

        // Option 1b: trigger a reset — the system generates the temporary password and
        // emails it; isTempPassword forces the user to change it at next login.
        String tempPassword = generateTempPassword();
        user.setPassword(passwordEncoder.encode(tempPassword));
        user.setIsTempPassword(true);
        user = userRepository.save(user);

        try {
            emailService.sendTempPasswordEmail(user.getEmail(), tempPassword);
        } catch (Exception e) {
            log.warn("Could not email temporary password to {}: {}", user.getEmail(), e.getMessage());
        }
        
        // Log administrative change
        String reason = request.getReason() != null ? request.getReason() : "Password reset by administrator";
        logAdminChange(
                admin,
                "PASSWORD_RESET",
                "USER",
                user.getId(),
                user.getEmail(),
                "password",
                "***", // Don't log actual passwords
                "***",
                String.format("Password reset for user %s (temporary password emailed). Reason: %s", user.getEmail(), reason)
        );
    }
    
    @Transactional
    public void deleteUser(Long id, String userEmail) {
        User requester = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        
        if (!PermissionUtil.canManageUsers(requester)) {
            throw new BusinessRuleException("Only authorized user managers can delete users");
        }
        
        // Prevent self-deletion
        if (requester.getId().equals(id)) {
            throw new BusinessRuleException("You cannot delete your own account");
        }
        
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + id));

        ensureAdminAccountIsManagedByAdmin(requester, user);

        if (user.getRole() == Role.ADMIN) {
            throw new BusinessRuleException("ADMIN accounts cannot be deleted; disable them instead");
        }

        String userEmailForLog = user.getEmail();
        String userIdForLog = user.getUserId();
        
        // Log administrative change before deletion
        logAdminChange(
                requester,
                "USER_DELETED",
                "USER",
                user.getId(),
                userEmailForLog,
                null,
                null,
                null,
                String.format("Deleted user account: %s (%s)", userEmailForLog, userIdForLog)
        );

        user.setIsDeleted(true);
        userRepository.save(user);
    }

    @Transactional
    public void activateUser(Long id, String userEmail) {
        User requester = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        if (!PermissionUtil.canManageUsers(requester)) {
            throw new BusinessRuleException("Only authorized user managers can activate users");
        }

        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + id));

        ensureAdminAccountIsManagedByAdmin(requester, user);

        if (!Boolean.TRUE.equals(user.getIsDeleted())) {
            throw new BusinessRuleException("User account is already active");
        }

        user.setIsDeleted(false);
        userRepository.save(user);

        logAdminChange(
                requester,
                "USER_ACTIVATED",
                "USER",
                user.getId(),
                user.getEmail(),
                null,
                null,
                null,
                String.format("Re-enabled (activated) user account: %s (%s)", user.getEmail(), user.getUserId())
        );
    }

    private void ensureAdminAccountIsManagedByAdmin(User requester, User target) {
        if (target.getRole() == Role.ADMIN && requester.getRole() != Role.ADMIN) {
            throw new BusinessRuleException("Only ADMIN can manage an ADMIN account");
        }
    }

    @Transactional(readOnly = true)
    public List<SignupRequestResponse> getPendingSignupRequests(String adminEmail) {
        User admin = userRepository.findByEmail(adminEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        if (!PermissionUtil.canApproveSignups(admin) && !PermissionUtil.isDelegatedSignupApprover(admin)) {
            throw new BusinessRuleException("Access denied: you are not authorized to view signup requests");
        }
        List<SignupRequest> requests = signupRequestRepository.findByStatus(SignupRequestStatus.PENDING);
        String track = PermissionUtil.signupApprovalTrack(admin.getRole());
        requests = requests.stream()
                .filter(sr -> track.equals(PermissionUtil.signupRequestTrack(sr.getRequestedRole())))
                .collect(Collectors.toList());
        return requests.stream()
                .map(this::mapToSignupRequestResponse)
                .collect(Collectors.toList());
    }

    @Transactional
    public UserResponse approveSignupRequest(Long requestId, String adminEmail) {
        User admin = userRepository.findByEmail(adminEmail)
                .orElseThrow(() -> new ResourceNotFoundException("Admin user not found"));
        SignupRequest sr = signupRequestRepository.findById(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("Signup request not found"));
        if (!PermissionUtil.canApproveSignupRequest(admin, sr)) {
            throw new BusinessRuleException("Access denied: you are not authorized to approve signup requests");
        }
        if (sr.getStatus() != SignupRequestStatus.PENDING) {
            throw new BusinessRuleException("Signup request has already been decided");
        }
        if (userRepository.existsByEmail(sr.getEmail())) {
            throw new BusinessRuleException("Email already exists in user accounts");
        }
        User user = new User();
        user.setUserId(sr.getUserId());
        user.setEmail(sr.getEmail());
        user.setPhone(sr.getPhone());
        user.setPassword(sr.getPasswordHash()); // already BCrypt-encoded
        user.setDepartment(sr.getDepartment());
        user.setRole(sr.getRequestedRole());
        user.setOtpEnabled(false);
        user = userRepository.save(user);
        sr.setStatus(SignupRequestStatus.APPROVED);
        signupRequestRepository.save(sr);
        logAdminChange(admin, "SIGNUP_REQUEST_APPROVED", "SIGNUP_REQUEST", sr.getId(), sr.getEmail(),
                null, null, null,
                String.format("Approved signup request for %s (%s) with role %s", sr.getEmail(), sr.getUserId(), sr.getRequestedRole()));
        notificationService.notifyApplicantOfApproval(sr);
        return mapToResponse(user);
    }

    @Transactional
    public void rejectSignupRequest(Long requestId, String reason, String adminEmail) {
        User admin = userRepository.findByEmail(adminEmail)
                .orElseThrow(() -> new ResourceNotFoundException("Admin user not found"));
        SignupRequest sr = signupRequestRepository.findById(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("Signup request not found"));
        if (!PermissionUtil.canApproveSignupRequest(admin, sr)) {
            throw new BusinessRuleException("Access denied: you are not authorized to reject signup requests");
        }
        if (sr.getStatus() != SignupRequestStatus.PENDING) {
            throw new BusinessRuleException("Signup request has already been decided");
        }
        sr.setStatus(SignupRequestStatus.REJECTED);
        sr.setRejectionReason(reason);
        signupRequestRepository.save(sr);
        logAdminChange(admin, "SIGNUP_REQUEST_REJECTED", "SIGNUP_REQUEST", sr.getId(), sr.getEmail(),
                null, null, null,
                String.format("Rejected signup request for %s (%s). Reason: %s", sr.getEmail(), sr.getUserId(), reason));
        notificationService.notifyApplicantOfRejection(sr, reason);
    }

    /** Max delegated backup signup approvers per track. */
    private static final int MAX_DELEGATED_APPROVERS_PER_TRACK = 2;

    /**
     * ADMIN grants an auditor backup signup-approval for their track (max 2 per track).
     * Directors remain permanent approvers regardless of this flag.
     */
    @Transactional
    public UserResponse assignSignupApprovalDelegation(Long userId, String adminEmail) {
        User admin = userRepository.findByEmail(adminEmail)
                .orElseThrow(() -> new ResourceNotFoundException("Admin user not found"));
        if (admin.getRole() != Role.ADMIN) {
            throw new BusinessRuleException("Access denied: only ADMIN can assign signup approval delegation");
        }
        User target = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + userId));
        String track = PermissionUtil.delegationTrack(target.getRole());
        if (track == null) {
            throw new BusinessRuleException("Signup approval delegation can only be granted to INTERNAL_AUDITOR (AUDIT track) or QMS_AUDITOR (QMS track) users");
        }
        if (Boolean.TRUE.equals(target.getSignupApprovalDelegated())) {
            return mapToResponse(target); // idempotent — already delegated
        }
        long delegatedCount = userRepository.findByRoleAndSignupApprovalDelegatedTrue(target.getRole()).size();
        if (delegatedCount >= MAX_DELEGATED_APPROVERS_PER_TRACK) {
            throw new BusinessRuleException("Maximum of " + MAX_DELEGATED_APPROVERS_PER_TRACK + " delegated signup approvers reached for the " + track + " track");
        }
        target.setSignupApprovalDelegated(true);
        userRepository.save(target);
        logAdminChange(admin, "SIGNUP_APPROVAL_DELEGATED", "USER", target.getId(), target.getEmail(),
                "signupApprovalDelegated", "false", "true",
                String.format("Delegated signup approval to %s (%s) as backup approver for the %s track", target.getEmail(), target.getUserId(), track));
        return mapToResponse(target);
    }

    /** ADMIN revokes an auditor's delegated backup signup-approval capability. */
    @Transactional
    public UserResponse removeSignupApprovalDelegation(Long userId, String adminEmail) {
        User admin = userRepository.findByEmail(adminEmail)
                .orElseThrow(() -> new ResourceNotFoundException("Admin user not found"));
        if (admin.getRole() != Role.ADMIN) {
            throw new BusinessRuleException("Access denied: only ADMIN can remove signup approval delegation");
        }
        User target = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + userId));
        if (!Boolean.TRUE.equals(target.getSignupApprovalDelegated())) {
            return mapToResponse(target); // idempotent — nothing to revoke
        }
        target.setSignupApprovalDelegated(false);
        userRepository.save(target);
        logAdminChange(admin, "SIGNUP_APPROVAL_DELEGATION_REMOVED", "USER", target.getId(), target.getEmail(),
                "signupApprovalDelegated", "true", "false",
                String.format("Removed signup approval delegation from %s (%s)", target.getEmail(), target.getUserId()));
        return mapToResponse(target);
    }

    private void logAdminChange(
            User admin,
            String actionType,
            String targetType,
            Long targetId,
            String targetIdentifier,
            String fieldName,
            String oldValue,
            String newValue,
            String description
    ) {
        AdministrativeChangeLog log = new AdministrativeChangeLog();
        log.setAdminUser(admin);
        log.setActionType(actionType);
        log.setTargetType(targetType);
        log.setTargetId(targetId);
        log.setTargetIdentifier(targetIdentifier);
        log.setFieldName(fieldName);
        log.setOldValue(oldValue);
        log.setNewValue(newValue);
        log.setDescription(description);
        adminChangeLogRepository.save(log);
    }

    private String generateTempPassword() {
        String chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789";
        SecureRandom random = new SecureRandom();
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 8; i++) {
            sb.append(chars.charAt(random.nextInt(chars.length())));
        }
        return sb.toString();
    }
    
    private SignupRequestResponse mapToSignupRequestResponse(rra.gov.rw.audit.model.SignupRequest sr) {
        return SignupRequestResponse.builder()
                .id(sr.getId())
                .userId(sr.getUserId())
                .email(sr.getEmail())
                .phone(sr.getPhone())
                .department(sr.getDepartment())
                .requestedRole(sr.getRequestedRole() != null ? sr.getRequestedRole().name() : null)
                .status(sr.getStatus() != null ? sr.getStatus().name() : null)
                .rejectionReason(sr.getRejectionReason())
                .createdAt(sr.getCreatedAt())
                .build();
    }

    private UserResponse mapToResponse(User user) {
        return UserResponse.builder()
                .id(user.getId())
                .userId(user.getUserId())
                .email(user.getEmail())
                .phone(user.getPhone())
                .department(user.getDepartment())
                .role(user.getRole())
                .createdAt(user.getCreatedAt())
                .updatedAt(user.getUpdatedAt())
                .deleted(Boolean.TRUE.equals(user.getIsDeleted()))
                .signupApprovalDelegated(Boolean.TRUE.equals(user.getSignupApprovalDelegated()))
                .build();
    }
}

