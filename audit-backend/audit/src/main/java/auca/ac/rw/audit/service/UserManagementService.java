package auca.ac.rw.audit.service;

import auca.ac.rw.audit.dto.CreateUserRequest;
import auca.ac.rw.audit.dto.PasswordResetRequest;
import auca.ac.rw.audit.dto.SignupRequestResponse;
import auca.ac.rw.audit.dto.UserResponse;
import auca.ac.rw.audit.dto.UserUpdateRequest;
import auca.ac.rw.audit.model.AdministrativeChangeLog;
import auca.ac.rw.audit.model.Role;
import auca.ac.rw.audit.model.SignupRequest;
import auca.ac.rw.audit.model.SignupRequestStatus;
import auca.ac.rw.audit.model.User;
import auca.ac.rw.audit.repository.AdministrativeChangeLogRepository;
import auca.ac.rw.audit.repository.SignupRequestRepository;
import auca.ac.rw.audit.repository.UserRepository;
import auca.ac.rw.audit.util.PermissionUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class UserManagementService {
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AdministrativeChangeLogRepository adminChangeLogRepository;
    private final SignupRequestRepository signupRequestRepository;

    @Lazy
    @Autowired
    private NotificationService notificationService;
    
    @Transactional(readOnly = true)
    public List<UserResponse> getAllUsers(String userEmail) {
        User requester = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new RuntimeException("User not found"));
        
        if (!PermissionUtil.canManageUsersAndBackups(requester)) {
            throw new RuntimeException("Only the Internal Audit Director can view all users");
        }
        
        return userRepository.findAll().stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }
    
    @Transactional(readOnly = true)
    public UserResponse getUserById(Long id, String userEmail) {
        User requester = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new RuntimeException("User not found"));
        
        User user = userRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("User not found with id: " + id));
        
        if (!PermissionUtil.canManageUsersAndBackups(requester) && !requester.getId().equals(id)) {
            throw new RuntimeException("You do not have permission to view this user");
        }
        
        return mapToResponse(user);
    }
    
    @Transactional(readOnly = true)
    public UserResponse getUserByEmail(String email, String userEmail) {
        User requester = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new RuntimeException("User not found"));
        
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("User not found"));
        
        if (!PermissionUtil.canManageUsersAndBackups(requester) && !requester.getEmail().equals(email)) {
            throw new RuntimeException("You do not have permission to view this user");
        }
        
        return mapToResponse(user);
    }
    
    @Transactional
    public UserResponse updateUser(Long id, UserUpdateRequest request, String userEmail) {
        User requester = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new RuntimeException("User not found"));
        
        User user = userRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("User not found with id: " + id));
        
        if (!PermissionUtil.canManageUsersAndBackups(requester) && !requester.getId().equals(id)) {
            throw new RuntimeException("You do not have permission to update this user");
        }
        
        if (request.getRole() != null && !PermissionUtil.canManageUsersAndBackups(requester)) {
            throw new RuntimeException("Only the Internal Audit Director can change user roles");
        }
        
        // Update user fields
        if (request.getUserId() != null) {
            // Check if userId is already taken by another user
            userRepository.findByUserId(request.getUserId())
                    .ifPresent(existingUser -> {
                        if (!existingUser.getId().equals(id)) {
                            throw new RuntimeException("User ID already exists");
                        }
                    });
            user.setUserId(request.getUserId());
        }
        
        if (request.getEmail() != null) {
            // Check if email is already taken by another user
            userRepository.findByEmail(request.getEmail())
                    .ifPresent(existingUser -> {
                        if (!existingUser.getId().equals(id)) {
                            throw new RuntimeException("Email already exists");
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
        
        if (request.getRole() != null && PermissionUtil.canManageUsersAndBackups(requester)) {
            Role newRole = request.getRole();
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
                .orElseThrow(() -> new RuntimeException("Admin user not found"));
        
        if (!PermissionUtil.canManageUsersAndBackups(admin)) {
            throw new RuntimeException("Only Directors and Team Leaders can manage users");
        }
        
        // Check if email already exists
        if (userRepository.existsByEmail(request.getEmail())) {
            throw new RuntimeException("Email already exists");
        }
        
        // Check if userId already exists
        if (userRepository.existsByUserId(request.getUserId())) {
            throw new RuntimeException("User ID already exists");
        }
        
        // Validate role
        Role role;
        try {
            role = Role.valueOf(request.getRole().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new RuntimeException("Invalid role: " + request.getRole());
        }
        
        User user = new User();
        user.setUserId(request.getUserId());
        user.setEmail(request.getEmail());
        user.setPhone(request.getPhone());
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setDepartment(request.getDepartment());
        user.setRole(role);
        user.setOtpEnabled(false);
        
        user = userRepository.save(user);
        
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
                String.format("Created user account: %s (%s) with role %s", user.getEmail(), user.getUserId(), role)
        );
        
        return mapToResponse(user);
    }
    
    @Transactional
    public void resetPassword(Long userId, PasswordResetRequest request, String adminEmail) {
        User admin = userRepository.findByEmail(adminEmail)
                .orElseThrow(() -> new RuntimeException("Admin user not found"));
        
        if (!PermissionUtil.canManageUsersAndBackups(admin)) {
            throw new RuntimeException("Only the Internal Audit Director can reset passwords");
        }
        
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found with id: " + userId));
        
        user.setPassword(passwordEncoder.encode(request.getNewPassword()));
        user = userRepository.save(user);
        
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
                String.format("Password reset for user %s. Reason: %s", user.getEmail(), reason)
        );
    }
    
    @Transactional
    public void deleteUser(Long id, String userEmail) {
        User requester = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new RuntimeException("User not found"));
        
        if (!PermissionUtil.canManageUsersAndBackups(requester)) {
            throw new RuntimeException("Only the Internal Audit Director can delete users");
        }
        
        // Prevent self-deletion
        if (requester.getId().equals(id)) {
            throw new RuntimeException("You cannot delete your own account");
        }
        
        User user = userRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("User not found with id: " + id));
        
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
    
    @Transactional(readOnly = true)
    public List<SignupRequestResponse> getPendingSignupRequests(String adminEmail) {
        User admin = userRepository.findByEmail(adminEmail)
                .orElseThrow(() -> new RuntimeException("User not found"));
        if (!PermissionUtil.canApproveSignups(admin)) {
            throw new RuntimeException("Access denied: only directors can view signup requests");
        }
        return signupRequestRepository.findByStatus(SignupRequestStatus.PENDING).stream()
                .map(this::mapToSignupRequestResponse)
                .collect(Collectors.toList());
    }

    @Transactional
    public UserResponse approveSignupRequest(Long requestId, String adminEmail) {
        User admin = userRepository.findByEmail(adminEmail)
                .orElseThrow(() -> new RuntimeException("Admin user not found"));
        if (!PermissionUtil.canApproveSignups(admin)) {
            throw new RuntimeException("Access denied: only directors can approve signup requests");
        }
        auca.ac.rw.audit.model.SignupRequest sr = signupRequestRepository.findById(requestId)
                .orElseThrow(() -> new RuntimeException("Signup request not found"));
        if (sr.getStatus() != SignupRequestStatus.PENDING) {
            throw new RuntimeException("Signup request has already been decided");
        }
        if (userRepository.existsByEmail(sr.getEmail())) {
            throw new RuntimeException("Email already exists in user accounts");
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
                .orElseThrow(() -> new RuntimeException("Admin user not found"));
        if (!PermissionUtil.canApproveSignups(admin)) {
            throw new RuntimeException("Access denied: only directors can reject signup requests");
        }
        auca.ac.rw.audit.model.SignupRequest sr = signupRequestRepository.findById(requestId)
                .orElseThrow(() -> new RuntimeException("Signup request not found"));
        if (sr.getStatus() != SignupRequestStatus.PENDING) {
            throw new RuntimeException("Signup request has already been decided");
        }
        sr.setStatus(SignupRequestStatus.REJECTED);
        sr.setRejectionReason(reason);
        signupRequestRepository.save(sr);
        logAdminChange(admin, "SIGNUP_REQUEST_REJECTED", "SIGNUP_REQUEST", sr.getId(), sr.getEmail(),
                null, null, null,
                String.format("Rejected signup request for %s (%s). Reason: %s", sr.getEmail(), sr.getUserId(), reason));
        notificationService.notifyApplicantOfRejection(sr, reason);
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
    
    private SignupRequestResponse mapToSignupRequestResponse(auca.ac.rw.audit.model.SignupRequest sr) {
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
                .build();
    }
}

