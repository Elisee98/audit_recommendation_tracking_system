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
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Login (email or userId, optional OTP second factor), public signup
 * (PENDING approval), forgot/reset password and OTP preference. Ported from
 * the monolith {@code AuthService} with the same messages and audit entries.
 */
@Service
public class AuthService {

    private static final String PASSWORD_POLICY = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d).{8,}$";

    private final UserRepository userRepository;
    private final SignupRequestRepository signupRequestRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;
    private final OtpService otpService;
    private final NotificationClient notificationClient;
    private final AuditLogger auditLogger;

    public AuthService(UserRepository userRepository,
                       SignupRequestRepository signupRequestRepository,
                       PasswordEncoder passwordEncoder,
                       JwtUtil jwtUtil,
                       OtpService otpService,
                       NotificationClient notificationClient,
                       AuditLogger auditLogger) {
        this.userRepository = userRepository;
        this.signupRequestRepository = signupRequestRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtUtil = jwtUtil;
        this.otpService = otpService;
        this.notificationClient = notificationClient;
        this.auditLogger = auditLogger;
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

    @Transactional
    public AuthResponse signup(SignupRequestDto request) {
        String normalizedEmail = request.getEmail().trim().toLowerCase();

        if (userRepository.existsByEmail(normalizedEmail)) {
            throw new IllegalArgumentException("Email already exists");
        }
        if (userRepository.existsByUserId(request.getUserId())) {
            throw new IllegalArgumentException("User ID already exists");
        }

        User.Role requestedRole = mapRequestedRole(request.getRequestedRole());

        if (signupRequestRepository.existsByEmailAndStatus(normalizedEmail, SignupRequestStatus.PENDING)) {
            throw new IllegalArgumentException("A pending signup request already exists for this email");
        }
        if (signupRequestRepository.existsByUserIdAndStatus(request.getUserId(), SignupRequestStatus.PENDING)) {
            throw new IllegalArgumentException("A pending signup request already exists for this User ID");
        }

        SignupRequest signupRequest = new SignupRequest();
        signupRequest.setUserId(request.getUserId());
        signupRequest.setEmail(normalizedEmail);
        signupRequest.setPhone(request.getPhone());
        signupRequest.setPasswordHash(passwordEncoder.encode(request.getPassword()));
        signupRequest.setDepartment(request.getDepartment());
        signupRequest.setSubUnit(request.getSubUnit());
        signupRequest.setRequestedRole(requestedRole);
        signupRequest.setStatus(SignupRequestStatus.PENDING);
        signupRequestRepository.save(signupRequest);

        notificationClient.notifyDirectorsOfSignupRequest(signupRequest);

        auditLogger.recordAnonymously(normalizedEmail, "SIGNUP", "AUTH", normalizedEmail,
                AuditLogger.OUTCOME_SUCCESS, "Signup request submitted for role: " + requestedRole);

        return new AuthResponse(null, request.getUserId(), normalizedEmail, request.getPhone(),
                request.getDepartment(), null, null, "Signup request submitted. Awaiting approval.",
                false, null, false);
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

    private User.Role mapRequestedRole(String requestedRole) {
        if (requestedRole != null) {
            if ("QMS_AUDITOR".equals(requestedRole)) {
                return User.Role.QMS_AUDITOR;
            }
            if ("INTERNAL_AUDITOR".equals(requestedRole)) {
                return User.Role.INTERNAL_AUDITOR;
            }
        }
        return User.Role.DEPARTMENTAL_STAFF;
    }

    private AuthResponse toAuthResponse(User user, String message) {
        return new AuthResponse(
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
    }
}