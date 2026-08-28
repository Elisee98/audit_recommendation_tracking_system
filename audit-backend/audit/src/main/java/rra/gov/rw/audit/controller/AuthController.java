package rra.gov.rw.audit.controller;

import rra.gov.rw.audit.dto.ApiError;
import rra.gov.rw.audit.dto.AuthResponse;
import rra.gov.rw.audit.dto.ForgotPasswordRequest;
import rra.gov.rw.audit.dto.LoginRequest;
import rra.gov.rw.audit.dto.OtpVerifyRequest;
import rra.gov.rw.audit.dto.ResetPasswordRequest;
import rra.gov.rw.audit.dto.SignupRequest;
import rra.gov.rw.audit.exception.BusinessRuleException;
import rra.gov.rw.audit.security.CurrentUser;
import rra.gov.rw.audit.security.JwtUtil;
import rra.gov.rw.audit.service.AuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
@Slf4j
public class AuthController {
    private final AuthService authService;
    private final JwtUtil jwtUtil;

    @PostMapping("/signup")
    public ResponseEntity<?> signup(@Valid @RequestBody SignupRequest request) {
        try {
            AuthResponse response = authService.signup(request);
            return ResponseEntity.ok(response);
        } catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(new ApiError(e.getMessage()));
        }
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<?> handleValidationErrors(MethodArgumentNotValidException ex) {
        String message = ex.getBindingResult().getFieldErrors().stream()
                .findFirst()
                .map(fe -> fe.getDefaultMessage())
                .orElse("Invalid request data");
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(new ApiError(message));
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@Valid @RequestBody LoginRequest request) {
        try {
            AuthResponse response = authService.login(request);
            attachToken(response);
            return ResponseEntity.ok(response);
        } catch (BusinessRuleException e) {
            return handleLoginRuleViolation(e);
        } catch (Exception e) {
            log.error("Unexpected error during login for {}", request.getEmail(), e);
            return unauthorizedCredentials();
        }
    }

    @PostMapping("/verify-otp")
    public ResponseEntity<?> verifyOtp(@RequestBody OtpVerifyRequest request) {
        try {
            AuthResponse response = authService.verifyLoginOtp(request.getEmail(), request.getOtp());
            attachToken(response);
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(new ApiError(e.getMessage()));
        }
    }

    @PostMapping("/resend-otp")
    public ResponseEntity<?> resendOtp(@RequestBody LoginRequest request) {
        try {
            AuthResponse response = authService.login(request);
            return ResponseEntity.ok(response);
        } catch (BusinessRuleException e) {
            return handleLoginRuleViolation(e);
        } catch (Exception e) {
            return unauthorizedCredentials();
        }
    }

    /**
     * Credential errors must stay generic (no account enumeration), but
     * operational failures such as an undeliverable OTP email must surface
     * their truthful message instead of masquerading as wrong credentials.
     */
    private ResponseEntity<?> handleLoginRuleViolation(BusinessRuleException e) {
        String msg = e.getMessage() == null ? "" : e.getMessage();
        if (msg.contains("Invalid email/userId or password")) {
            return unauthorizedCredentials();
        }
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(new ApiError(msg));
    }

    private ResponseEntity<?> unauthorizedCredentials() {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(new ApiError("Invalid email or password"));
    }

    @PostMapping("/forgot-password")
    public ResponseEntity<?> forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
        try {
            authService.forgotPassword(request.getEmail());
            return ResponseEntity.ok(new ApiError("If an account exists for this email, a verification code has been sent"));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(new ApiError(e.getMessage()));
        }
    }

    @GetMapping("/otp-preference")
    public ResponseEntity<?> getOtpPreference(@CurrentUser String email) {
        try {
            boolean enabled = authService.getOtpPreference(email);
            return ResponseEntity.ok(Map.of("otpEnabled", enabled));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(new ApiError(e.getMessage()));
        }
    }

    @PatchMapping("/otp-preference")
    public ResponseEntity<?> setOtpPreference(
            @CurrentUser String email,
            @RequestBody Map<String, Boolean> body) {
        try {
            boolean enabled = Boolean.TRUE.equals(body.get("otpEnabled"));
            authService.setOtpPreference(email, enabled);
            return ResponseEntity.ok(Map.of("otpEnabled", enabled));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(new ApiError(e.getMessage()));
        }
    }

    @PostMapping("/reset-password")
    public ResponseEntity<?> resetPassword(@Valid @RequestBody ResetPasswordRequest request, @RequestParam String email) {
        try {
            authService.resetPassword(email, request.getOtp(), request.getNewPassword(), request.getConfirmPassword());
            return ResponseEntity.ok(new ApiError("Password reset successfully"));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(new ApiError(e.getMessage()));
        }
    }

    private void attachToken(AuthResponse response) {
        if (response.getEmail() != null && !"OTP_SENT".equals(response.getMessage())) {
            String role = response.getRole() != null ? response.getRole().name() : "";
            response.setToken(jwtUtil.generateToken(response.getEmail(), role));
        }
    }

}
