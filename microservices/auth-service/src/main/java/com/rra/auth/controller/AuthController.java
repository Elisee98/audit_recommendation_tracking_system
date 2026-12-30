package com.rra.auth.controller;

import java.util.Map;

import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import com.rra.auth.dto.AuthResponse;
import com.rra.auth.dto.LoginRequest;
import com.rra.auth.dto.ForgotPasswordRequest;
import com.rra.auth.dto.ResetPasswordRequest;
import com.rra.auth.dto.SignupRequestDto;
import com.rra.auth.model.User;
import com.rra.auth.security.CurrentUser;
import com.rra.auth.security.JwtUtil;
import com.rra.auth.service.AuthService;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final JwtUtil jwtUtil;

    public AuthController(AuthService authService, JwtUtil jwtUtil) {
        this.authService = authService;
        this.jwtUtil = jwtUtil;
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        AuthResponse response = authService.login(request);
        attachToken(response);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/signup")
    public ResponseEntity<AuthResponse> signup(@Valid @RequestBody SignupRequestDto request) {
        return ResponseEntity.ok(authService.signup(request));
    }

    @PostMapping("/verify-otp")
    public ResponseEntity<AuthResponse> verifyOtp(@RequestBody com.rra.auth.dto.OtpVerifyRequest request) {
        AuthResponse response = authService.verifyLoginOtp(request.getEmail(), request.getOtp());
        attachToken(response);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/resend-otp")
    public ResponseEntity<AuthResponse> resendOtp(@Valid @RequestBody LoginRequest request) {
        AuthResponse response = authService.login(request);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/forgot-password")
    public ResponseEntity<Map<String, String>> forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
        return ResponseEntity.ok(Map.of("message", authService.forgotPassword(request.getEmail())));
    }

    @PostMapping("/reset-password")
    public ResponseEntity<Map<String, String>> resetPassword(@RequestParam String email,
                                                             @Valid @RequestBody ResetPasswordRequest request) {
        String message = authService.resetPassword(email, request.getOtp(),
                request.getNewPassword(), request.getConfirmPassword());
        return ResponseEntity.ok(Map.of("message", message));
    }

    @GetMapping("/otp-preference")
    public ResponseEntity<Map<String, Boolean>> getOtpPreference(@CurrentUser User currentUser) {
        return ResponseEntity.ok(Map.of("otpEnabled", authService.getOtpPreference(currentUser.getEmail())));
    }

    @PatchMapping("/otp-preference")
    public ResponseEntity<Map<String, Boolean>> setOtpPreference(@CurrentUser User currentUser,
                                                                 @RequestBody Map<String, Boolean> body) {
        boolean enabled = Boolean.TRUE.equals(body.get("otpEnabled"));
        return ResponseEntity.ok(Map.of("otpEnabled", authService.setOtpPreference(currentUser.getEmail(), enabled)));
    }

    private void attachToken(AuthResponse response) {
        if (response.getEmail() != null && !"OTP_SENT".equals(response.getMessage())) {
            response.setToken(jwtUtil.generateToken(response.getEmail(),
                    response.getRole() == null ? "" : response.getRole(),
                    response.getDepartment()));
        }
    }
}
