package rra.gov.rw.audit.service;

import rra.gov.rw.audit.dto.AuthResponse;
import rra.gov.rw.audit.dto.LoginRequest;
import rra.gov.rw.audit.dto.SignupRequest;
import rra.gov.rw.audit.model.Role;
import rra.gov.rw.audit.model.SignupRequestStatus;
import rra.gov.rw.audit.model.User;
import rra.gov.rw.audit.repository.SignupRequestRepository;
import rra.gov.rw.audit.repository.UserRepository;
import rra.gov.rw.audit.exception.BusinessRuleException;
import rra.gov.rw.audit.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AuthService {
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final SignupRequestRepository signupRequestRepository;
    private final OtpService otpService;
    @Lazy
    @Autowired
    private NotificationService notificationService;

    @Transactional
    public AuthResponse signup(SignupRequest request) {
        if (userRepository.existsByEmail(request.getEmail())) {
            throw new BusinessRuleException("Email already exists");
        }
        if (userRepository.existsByUserId(request.getUserId())) {
            throw new BusinessRuleException("User ID already exists");
        }

        // Determine requested role — only auditor roles are self-selectable; everything else
        // defaults to DEPARTMENTAL_STAFF. Privilege escalation is prevented at approval time.
        String requestedRole = request.getRequestedRole();
        Role role;
        if ("QMS_AUDITOR".equals(requestedRole)) {
            role = Role.QMS_AUDITOR;
        } else if ("INTERNAL_AUDITOR".equals(requestedRole)) {
            role = Role.INTERNAL_AUDITOR;
        } else {
            role = Role.DEPARTMENTAL_STAFF;
        }

        // All signups go through the pending-approval workflow — no account is created until approved
        if (signupRequestRepository.existsByEmailAndStatus(request.getEmail().trim().toLowerCase(), SignupRequestStatus.PENDING)) {
            throw new BusinessRuleException("A pending signup request already exists for this email");
        }
        if (signupRequestRepository.existsByUserIdAndStatus(request.getUserId(), SignupRequestStatus.PENDING)) {
            throw new BusinessRuleException("A pending signup request already exists for this User ID");
        }

        String hash = passwordEncoder.encode(request.getPassword());
        rra.gov.rw.audit.model.SignupRequest sr = rra.gov.rw.audit.model.SignupRequest.builder()
            .userId(request.getUserId())
            .email(request.getEmail().trim().toLowerCase())
            .phone(request.getPhone())
            .passwordHash(hash)
            .department(request.getDepartment())
            .requestedRole(role)
            .status(SignupRequestStatus.PENDING)
            .build();
        sr = signupRequestRepository.save(sr);
        notificationService.notifyDirectorsOfSignupRequest(sr);
        return new AuthResponse(null, sr.getUserId(), sr.getEmail(), sr.getPhone(),
                sr.getDepartment(), null, "Signup request submitted. Awaiting approval.", false);
    }

    public AuthResponse login(LoginRequest request) {
        String loginKey = request.getEmail() != null ? request.getEmail().trim() : "";
        // Match email case-insensitively (stored emails are lowercase from seeding / signup)
        User user = userRepository.findByEmailIgnoreCase(loginKey)
                .or(() -> userRepository.findByEmail(loginKey))
                .or(() -> userRepository.findByUserId(loginKey))
                .orElseThrow(() -> new BusinessRuleException("Invalid email/userId or password"));

        String providedPassword = request.getPassword() != null ? request.getPassword().trim() : "";
        if (!passwordEncoder.matches(providedPassword, user.getPassword())) {
            throw new BusinessRuleException("Invalid email/userId or password");
        }

        if (Boolean.TRUE.equals(user.getIsDeleted())) {
            throw new BusinessRuleException("This account has been deactivated. Please contact the administrator.");
        }

        // If user opted out of OTP, log in directly
        if (Boolean.FALSE.equals(user.getOtpEnabled())) {
            AuthResponse response = new AuthResponse(user.getId(), user.getUserId(), user.getEmail(), user.getPhone(),
                    user.getDepartment(), user.getRole(), "Login successful", user.getIsTempPassword());
            response.setSignupApprovalDelegated(Boolean.TRUE.equals(user.getSignupApprovalDelegated()));
            return response;
        }

        // Credentials verified — send OTP and wait for second factor
        otpService.sendLoginOtp(user.getEmail());
        return new AuthResponse(null, null, user.getEmail(), null, null, null, "OTP_SENT", false);
    }

    @Transactional
    public AuthResponse verifyLoginOtp(String email, String otp) {
        if (!otpService.verifyOtp(email, otp)) {
            throw new BusinessRuleException("Invalid or expired verification code. Please try again.");
        }
        User user = userRepository.findByEmailIgnoreCase(email)
                .or(() -> userRepository.findByEmail(email))
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        AuthResponse response = new AuthResponse(user.getId(), user.getUserId(), user.getEmail(), user.getPhone(),
                user.getDepartment(), user.getRole(), "Login successful", user.getIsTempPassword());
        response.setSignupApprovalDelegated(Boolean.TRUE.equals(user.getSignupApprovalDelegated()));
        return response;
    }

    /**
     * Request a password reset. If an account exists for the email, a one-time
     * verification code is sent to it. The user's current password is NOT
     * touched here — it is only changed once the code is verified in
     * {@link #resetPassword}. A generic response is returned regardless of
     * whether the account exists, to avoid account enumeration.
     */
    @Transactional
    public void forgotPassword(String email) {
        userRepository.findByEmailIgnoreCase(email.trim())
                .or(() -> userRepository.findByEmail(email.trim()))
                .ifPresent(user -> otpService.sendLoginOtp(user.getEmail()));
    }

    /**
     * Reset a user's password.
     * <p>
     * An unauthenticated caller must prove ownership of the account by passing
     * a valid, unexpired verification code that was sent to that email.
     * A caller authenticated as the same account (e.g. changing a temporary
     * password, or the Settings page) may reset without a code.
     */
    @Transactional
    public void resetPassword(String email, String otp, String newPassword, String confirmPassword) {
        if (!newPassword.equals(confirmPassword)) {
            throw new BusinessRuleException("Passwords do not match");
        }

        if (!newPassword.matches("^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d).{8,}$")) {
            throw new BusinessRuleException("Password must be at least 8 characters and include an uppercase letter, a lowercase letter, and a number");
        }

        if (!isAuthenticatedOwner(email) && !otpService.verifyOtp(email, otp)) {
            throw new BusinessRuleException("Invalid or expired verification code. Please try again.");
        }

        User user = userRepository.findByEmailIgnoreCase(email.trim())
                .orElseThrow(() -> new ResourceNotFoundException("User not found with email: " + email));

        user.setPassword(passwordEncoder.encode(newPassword));
        user.setIsTempPassword(false); // Clear temp password flag
        userRepository.save(user);
    }

    private boolean isAuthenticatedOwner(String email) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null
                && auth.isAuthenticated()
                && !(auth instanceof AnonymousAuthenticationToken)
                && email != null
                && email.trim().equalsIgnoreCase(auth.getName());
    }

    public boolean getOtpPreference(String email) {
        User user = userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        return !Boolean.FALSE.equals(user.getOtpEnabled()); // default true if null
    }

    @Transactional
    public void setOtpPreference(String email, boolean enabled) {
        User user = userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        user.setOtpEnabled(enabled);
        userRepository.save(user);
    }
}

