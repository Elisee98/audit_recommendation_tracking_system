package com.rra.auth.service;

import com.rra.auth.audit.AuditLogger;
import com.rra.auth.client.NotificationClient;
import com.rra.auth.dto.AuthResponse;
import com.rra.auth.dto.LoginRequest;
import com.rra.auth.dto.SignupRequestDto;
import com.rra.auth.exception.ResourceNotFoundException;
import com.rra.auth.model.SignupRequest;
import com.rra.auth.model.SignupRequestStatus;
import com.rra.auth.model.User;
import com.rra.auth.repository.SignupRequestRepository;
import com.rra.auth.repository.UserRepository;
import com.rra.auth.security.JwtUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Login (email or userId, optional OTP second factor), forgot/reset password
 * and OTP preference. User creation and pending signup approvals are handled by
 * the authenticated user-management workflow. Ported from
 * the monolith {@code AuthService} with the same messages and audit entries.
 */
@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    private static final String PASSWORD_POLICY = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d).{8,}$";

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;
    private final OtpService otpService;
    private final AuditLogger auditLogger;
    private final SignupRequestRepository signupRequestRepository;
    private final NotificationClient notificationClient;

    public AuthService(UserRepository userRepository,
                       PasswordEncoder passwordEncoder,
                       JwtUtil jwtUtil,
                       OtpService otpService,
                       AuditLogger auditLogger,
                       SignupRequestRepository signupRequestRepository,
                       NotificationClient notificationClient) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtUtil = jwtUtil;
        this.otpService = otpService;
        this.auditLogger = auditLogger;
        this.signupRequestRepository = signupRequestRepository;
        this.notificationClient = notificationClient;
    }

    /**
     * Public signup — restored from the monolith (was dropped in the
     * microservices split, breaking Login.js). All signups go through the
     * pending-approval workflow: no User row is created until a director
     * approves via POST /api/users/signup-requests/{id}/approve.
     * Only auditor roles are self-selectable; everything else defaults to
     * DEPARTMENTAL_STAFF to prevent privilege escalation.
     */
    @Transactional
    public AuthResponse signup(SignupRequestDto request) {
        String normalizedEmail = request.getEmail() == null ? "" : request.getEmail().trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new IllegalArgumentException("Email already exists");
        }
        if (userRepository.existsByUserId(request.getUserId())) {
            throw new IllegalArgumentException("User ID already exists");
        }

        String requestedRole = request.getRequestedRole();
        User.Role role;
        if ("QMS_AUDITOR".equals(requestedRole)) {
            role = User.Role.QMS_AUDITOR;
        } else if ("INTERNAL_AUDITOR".equals(requestedRole)) {
            role = User.Role.INTERNAL_AUDITOR;
        } else {
            role = User.Role.DEPARTMENTAL_STAFF;
        }

        if (signupRequestRepository.existsByEmailAndStatus(
                request.getEmail().trim().toLowerCase(), SignupRequestStatus.PENDING)) {
            throw new IllegalArgumentException("A pending signup request already exists for this email");
        }
        if (signupRequestRepository.existsByUserIdAndStatus(request.getUserId(), SignupRequestStatus.PENDING)) {
            throw new IllegalArgumentException("A pending signup request already exists for this User ID");
        }

        SignupRequest sr = new SignupRequest();
        sr.setUserId(request.getUserId());
        sr.setFullName(request.getFullName());
        sr.setEmail(request.getEmail().trim().toLowerCase());
        sr.setPhone(request.getPhone());
        sr.setPasswordHash(passwordEncoder.encode(request.getPassword()));
        sr.setDepartment(request.getDepartment());
        sr.setDivision(request.getDivision());
        sr.setSubUnit(request.getSubUnit());
        sr.setRequestedRole(role);
        sr.setStatus(SignupRequestStatus.PENDING);
        sr = signupRequestRepository.save(sr);

        try {
            notificationClient.notifyDirectorsOfSignupRequest(sr);
        } catch (Exception e) {
            log.warn("Signup notification failed for {}: {}", sr.getEmail(), e.getMessage());
        }
        auditLogger.recordAnonymously(sr.getEmail(), "SIGNUP", "SIGNUP_REQUEST", String.valueOf(sr.getId()),
                AuditLogger.OUTCOME_SUCCESS, "Signup request submitted for role: " + role);

        AuthResponse response = new AuthResponse(null, sr.getUserId(), sr.getEmail(), sr.getPhone(),
                sr.getDepartment(), sr.getSubUnit(), null,
                "Signup request submitted. Awaiting approval.", false, null, false);
        response.setDivision(sr.getDivision());
        return response;
    }

    @Transactional
    public AuthResponse login(LoginRequest request) {
        String loginKey = request.getEmail() != null ? request.getEmail().trim() : "";

        User user = userRepository.findByEmailIgnoreCase(loginKey)
                .or(() -> userRepository.findByEmail(loginKey))
                .or(() -> userRepository.findByUserId(loginKey))
                .orElse(null);

        if (user == null) {
            auditLogger.recordAnonymously(loginKey, "FAILED_LOGIN", "AUTH", loginKey,
                    AuditLogger.OUTCOME_FAILURE, "Failed login attempt for: " + loginKey);
            throw new IllegalArgumentException("Invalid email or password");
        }

        String providedPassword = request.getPassword() != null ? request.getPassword().trim() : "";
        if (!passwordEncoder.matches(providedPassword, user.getPassword())) {
            auditLogger.record(user, "FAILED_LOGIN", "AUTH", user.getEmail(),
                    AuditLogger.OUTCOME_FAILURE, "Failed login attempt: wrong password");
            throw new IllegalArgumentException("Invalid email or password");
        }

        if (Boolean.TRUE.equals(user.getIsDeleted())) {
            auditLogger.record(user, "FAILED_LOGIN", "AUTH", user.getEmail(),
                    AuditLogger.OUTCOME_FAILURE, "Login attempt on deactivated account");
            throw new IllegalArgumentException("This account has been deactivated. Please contact the administrator.");
        }

        if (Boolean.FALSE.equals(user.getOtpEnabled())) {
            auditLogger.record(user, "LOGIN", "AUTH", user.getEmail(),
                    AuditLogger.OUTCOME_SUCCESS, "Successful login");
            return toAuthResponse(user, "Login successful");
        }

        auditLogger.record(user, "LOGIN_OTP_SENT", "AUTH", user.getEmail(),
                AuditLogger.OUTCOME_SUCCESS, "Login credentials verified, OTP sent");
        otpService.sendLoginOtp(user.getEmail());
        return new AuthResponse(null, null, user.getEmail(), null, null, null,
                null, "OTP_SENT", false, null, false);
    }

    @Transactional
    public AuthResponse verifyLoginOtp(String email, String otp) {
        if (!otpService.verifyOtp(email, otp)) {
            auditLogger.recordAnonymously(email, "FAILED_LOGIN_OTP", "AUTH", email,
                    AuditLogger.OUTCOME_FAILURE, "Invalid or expired OTP during login");
            throw new IllegalArgumentException("Invalid or expired verification code. Please try again.");
        }

        User user = userRepository.findByEmailIgnoreCase(email)
                .or(() -> userRepository.findByEmail(email))
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        auditLogger.record(user, "LOGIN", "AUTH", user.getEmail(),
                AuditLogger.OUTCOME_SUCCESS, "Successful login via OTP verification");
        return toAuthResponse(user, "Login successful");
    }

    @Transactional(readOnly = true)
    public String forgotPassword(String email) {
        String key = email.trim();
        userRepository.findByEmailIgnoreCase(key)
                .or(() -> userRepository.findByEmail(key))
                .ifPresent(user -> otpService.sendLoginOtp(user.getEmail()));
        return "If an account exists for this email, a verification code has been sent";
    }

    @Transactional
    public String resetPassword(String email, String otp, String newPassword, String confirmPassword) {
        if (newPassword == null || !newPassword.equals(confirmPassword)) {
            throw new IllegalArgumentException("Passwords do not match");
        }
        if (newPassword.isEmpty() || !newPassword.matches(PASSWORD_POLICY)) {
            throw new IllegalArgumentException(
                    "Password must be at least 8 characters and include an uppercase letter, a lowercase letter, and a number");
        }

        if (!isAuthenticatedOwner(email) && !otpService.verifyOtp(email, otp)) {
            throw new IllegalArgumentException("Invalid or expired verification code. Please try again.");
        }

        User user = userRepository.findByEmailIgnoreCase(email.trim())
                .or(() -> userRepository.findByEmail(email.trim()))
                .orElseThrow(() -> new ResourceNotFoundException("User not found with email: " + email));

        user.setPassword(passwordEncoder.encode(newPassword));
        user.setIsTempPassword(false);
        userRepository.save(user);

        auditLogger.record(user, "PASSWORD_RESET", "AUTH", user.getEmail(),
                AuditLogger.OUTCOME_SUCCESS, "Password has been reset");
        return "Password reset successfully";
    }

    @Transactional(readOnly = true)
    public boolean getOtpPreference(String email) {
        User user = findByEmailFlexible(email.trim());
        return !Boolean.FALSE.equals(user.getOtpEnabled());
    }

    @Transactional
    public boolean setOtpPreference(String email, boolean enabled) {
        User user = findByEmailFlexible(email.trim());
        user.setOtpEnabled(enabled);
        userRepository.save(user);
        return enabled;
    }

    private User findByEmailFlexible(String email) {
        return userRepository.findByEmailIgnoreCase(email)
                .or(() -> userRepository.findByEmail(email))
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    private boolean isAuthenticatedOwner(String email) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken) {
            return false;
        }
        return email != null && email.trim().equalsIgnoreCase(authentication.getName());
    }

    private AuthResponse toAuthResponse(User user, String message) {
        AuthResponse response = new AuthResponse(
                user.getId(),
                user.getUserId(),
                user.getEmail(),
                user.getPhone(),
                user.getDepartment(),
                user.getSubUnit(),
                user.getRole() == null ? null : user.getRole().name(),
                message,
                Boolean.TRUE.equals(user.getIsTempPassword()),
                null,
                Boolean.TRUE.equals(user.getSignupApprovalDelegated()));
        response.setDivision(user.getDivision());
        return response;
    }
}
