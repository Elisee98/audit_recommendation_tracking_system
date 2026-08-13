package auca.ac.rw.audit.service;

import auca.ac.rw.audit.dto.AuthResponse;
import auca.ac.rw.audit.dto.LoginRequest;
import auca.ac.rw.audit.dto.SignupRequest;
import auca.ac.rw.audit.model.Role;
import auca.ac.rw.audit.model.SignupRequestStatus;
import auca.ac.rw.audit.model.User;
import auca.ac.rw.audit.repository.SignupRequestRepository;
import auca.ac.rw.audit.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;

@Service
@RequiredArgsConstructor
public class AuthService {
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;
    private final SignupRequestRepository signupRequestRepository;
    private final OtpService otpService;
    @Lazy
    @Autowired
    private NotificationService notificationService;

    @Transactional
    public AuthResponse signup(SignupRequest request) {
        if (userRepository.existsByEmail(request.getEmail())) {
            throw new RuntimeException("Email already exists");
        }
        if (userRepository.existsByUserId(request.getUserId())) {
            throw new RuntimeException("User ID already exists");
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
            throw new RuntimeException("A pending signup request already exists for this email");
        }
        if (signupRequestRepository.existsByUserIdAndStatus(request.getUserId(), SignupRequestStatus.PENDING)) {
            throw new RuntimeException("A pending signup request already exists for this User ID");
        }

        String hash = passwordEncoder.encode(request.getPassword());
        auca.ac.rw.audit.model.SignupRequest sr = auca.ac.rw.audit.model.SignupRequest.builder()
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
                .orElseThrow(() -> new RuntimeException("Invalid email/userId or password"));

        if (!passwordEncoder.matches(request.getPassword(), user.getPassword())) {
            throw new RuntimeException("Invalid email/userId or password");
        }

        if (Boolean.TRUE.equals(user.getIsDeleted())) {
            throw new RuntimeException("This account has been deactivated. Please contact the administrator.");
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
            throw new RuntimeException("Invalid or expired verification code. Please try again.");
        }
        User user = userRepository.findByEmailIgnoreCase(email)
                .or(() -> userRepository.findByEmail(email))
                .orElseThrow(() -> new RuntimeException("User not found"));
        AuthResponse response = new AuthResponse(user.getId(), user.getUserId(), user.getEmail(), user.getPhone(),
                user.getDepartment(), user.getRole(), "Login successful", user.getIsTempPassword());
        response.setSignupApprovalDelegated(Boolean.TRUE.equals(user.getSignupApprovalDelegated()));
        return response;
    }

    @Transactional
    public String forgotPassword(String email) {
        User user = userRepository.findByEmailIgnoreCase(email.trim())
                .orElseThrow(() -> new RuntimeException("User not found with email: " + email));

        // Generate temporary password
        String tempPassword = generateTempPassword();
        
        // Update user password and mark as temporary
        user.setPassword(passwordEncoder.encode(tempPassword));
        user.setIsTempPassword(true);
        userRepository.save(user);
        
        // Send email with temporary password
        emailService.sendTempPasswordEmail(email, tempPassword);
        
        return "Temporary password sent to your email";
    }
    
    @Transactional
    public void resetPassword(String email, String newPassword, String confirmPassword) {
        if (!newPassword.equals(confirmPassword)) {
            throw new RuntimeException("Passwords do not match");
        }

        if (!newPassword.matches("^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d).{8,}$")) {
            throw new RuntimeException("Password must be at least 8 characters and include an uppercase letter, a lowercase letter, and a number");
        }

        User user = userRepository.findByEmailIgnoreCase(email.trim())
                .orElseThrow(() -> new RuntimeException("User not found with email: " + email));
        
        user.setPassword(passwordEncoder.encode(newPassword));
        user.setIsTempPassword(false); // Clear temp password flag
        userRepository.save(user);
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

    public boolean getOtpPreference(String email) {
        User user = userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new RuntimeException("User not found"));
        return !Boolean.FALSE.equals(user.getOtpEnabled()); // default true if null
    }

    @Transactional
    public void setOtpPreference(String email, boolean enabled) {
        User user = userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new RuntimeException("User not found"));
        user.setOtpEnabled(enabled);
        userRepository.save(user);
    }
}

