package com.rra.auth.service;

import java.security.SecureRandom;
import java.time.Instant;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.rra.auth.model.OtpToken;
import com.rra.auth.repository.OtpTokenRepository;

/**
 * Six-digit numeric one-time passwords, valid for 5 minutes, single-use.
 * Mirrors the monolith {@code OtpService}: one token per (lowercased) email,
 * the newest token wins, and an undeliverable email never leaves a live code.
 */
@Service
public class OtpService {

    static final long OTP_TTL_SECONDS = 300;

    private static final SecureRandom RANDOM = new SecureRandom();

    private final OtpTokenRepository otpTokenRepository;
    private final EmailService emailService;

    public OtpService(OtpTokenRepository otpTokenRepository, EmailService emailService) {
        this.otpTokenRepository = otpTokenRepository;
        this.emailService = emailService;
    }

    @Transactional
    public void sendLoginOtp(String email) {
        String normalized = email.trim().toLowerCase();
        otpTokenRepository.deleteByEmail(normalized);

        OtpToken token = new OtpToken();
        token.setEmail(normalized);
        token.setCode(String.format("%06d", RANDOM.nextInt(1_000_000)));
        token.setExpiresAt(Instant.now().plusSeconds(OTP_TTL_SECONDS));
        otpTokenRepository.save(token);

        boolean sent = emailService.sendOtpEmail(normalized, token.getCode());
        if (!sent) {
            otpTokenRepository.deleteByEmail(normalized);
            throw new IllegalArgumentException(
                    "Could not send the verification code email. Please try again shortly or contact support.");
        }
    }

    @Transactional
    public boolean verifyOtp(String email, String otp) {
        String normalized = email == null ? "" : email.trim().toLowerCase();
        OtpToken token = otpTokenRepository.findFirstByEmailOrderByExpiresAtDesc(normalized)
                .orElse(null);
        if (token == null) {
            return false;
        }
        if (Instant.now().isAfter(token.getExpiresAt())) {
            otpTokenRepository.delete(token);
            return false;
        }
        String provided = otp == null ? "" : otp.trim();
        if (!token.getCode().equals(provided)) {
            return false;
        }
        otpTokenRepository.delete(token);
        return true;
    }

    @Scheduled(fixedDelay = 600_000)
    @Transactional
    public void deleteExpiredTokens() {
        otpTokenRepository.deleteExpired(Instant.now());
    }
}