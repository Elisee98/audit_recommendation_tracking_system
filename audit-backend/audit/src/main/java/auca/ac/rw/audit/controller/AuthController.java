package auca.ac.rw.audit.controller;

import auca.ac.rw.audit.dto.AuthResponse;
import auca.ac.rw.audit.dto.ForgotPasswordRequest;
import auca.ac.rw.audit.dto.LoginRequest;
import auca.ac.rw.audit.dto.OtpVerifyRequest;
import auca.ac.rw.audit.dto.ResetPasswordRequest;
import auca.ac.rw.audit.dto.SignupRequest;
import auca.ac.rw.audit.security.JwtUtil;
import auca.ac.rw.audit.service.AuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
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
                    .body(new ErrorResponse(e.getMessage()));
        }
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<?> handleValidationErrors(MethodArgumentNotValidException ex) {
        String message = ex.getBindingResult().getFieldErrors().stream()
                .findFirst()
                .map(fe -> fe.getDefaultMessage())
                .orElse("Invalid request data");
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(new ErrorResponse(message));
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@Valid @RequestBody LoginRequest request) {
        try {
            AuthResponse response = authService.login(request);
            attachToken(response);
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(new ErrorResponse("Invalid email or password"));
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
                    .body(new ErrorResponse(e.getMessage()));
        }
    }

    @PostMapping("/resend-otp")
    public ResponseEntity<?> resendOtp(@RequestBody LoginRequest request) {
        try {
            AuthResponse response = authService.login(request);
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(new ErrorResponse("Invalid credentials"));
        }
    }

    @PostMapping("/forgot-password")
    public ResponseEntity<?> forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
        try {
            authService.forgotPassword(request.getEmail());
            return ResponseEntity.ok(new SuccessResponse("Temporary password sent to your email"));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(new ErrorResponse(e.getMessage()));
        }
    }

    @GetMapping("/otp-preference")
    public ResponseEntity<?> getOtpPreference(@RequestHeader("X-User-Email") String email) {
        try {
            boolean enabled = authService.getOtpPreference(email);
            return ResponseEntity.ok(Map.of("otpEnabled", enabled));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(new ErrorResponse(e.getMessage()));
        }
    }

    @PatchMapping("/otp-preference")
    public ResponseEntity<?> setOtpPreference(
            @RequestHeader("X-User-Email") String email,
            @RequestBody Map<String, Boolean> body) {
        try {
            boolean enabled = Boolean.TRUE.equals(body.get("otpEnabled"));
            authService.setOtpPreference(email, enabled);
            return ResponseEntity.ok(Map.of("otpEnabled", enabled));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(new ErrorResponse(e.getMessage()));
        }
    }

    @PostMapping("/reset-password")
    public ResponseEntity<?> resetPassword(@Valid @RequestBody ResetPasswordRequest request, @RequestParam String email) {
        try {
            authService.resetPassword(email, request.getNewPassword(), request.getConfirmPassword());
            return ResponseEntity.ok(new SuccessResponse("Password reset successfully"));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(new ErrorResponse(e.getMessage()));
        }
    }

    /** Attaches a JWT token to the response when authentication succeeds (not OTP_SENT). */
    private void attachToken(AuthResponse response) {
        if (response.getEmail() != null && !"OTP_SENT".equals(response.getMessage())) {
            String role = response.getRole() != null ? response.getRole().name() : "";
            response.setToken(jwtUtil.generateToken(response.getEmail(), role));
        }
    }

    private static class SuccessResponse {
        private String message;
        public SuccessResponse(String message) { this.message = message; }
        public String getMessage() { return message; }
        public void setMessage(String message) { this.message = message; }
    }

    private static class ErrorResponse {
        private String message;
        public ErrorResponse(String message) { this.message = message; }
        public String getMessage() { return message; }
        public void setMessage(String message) { this.message = message; }
    }
}
