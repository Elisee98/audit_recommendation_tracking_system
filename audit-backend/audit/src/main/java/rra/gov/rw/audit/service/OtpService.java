package rra.gov.rw.audit.service;

import rra.gov.rw.audit.exception.BusinessRuleException;
import rra.gov.rw.audit.model.OtpToken;
import rra.gov.rw.audit.repository.OtpTokenRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
public class OtpService {

    private final EmailService emailService;
    private final OtpTokenRepository otpTokenRepository;

    private static final int    OTP_LENGTH      = 6;
    private static final long   OTP_TTL_SECONDS = 300; // 5 minutes
    private static final SecureRandom RANDOM    = new SecureRandom();

    /**
     * Generate and send an OTP; replaces any existing pending OTP for this email.
     * Throws {@link BusinessRuleException} with a sanitized message if the email
     * could not actually be dispatched — callers must never report "code sent"
     * when SMTP delivery failed, otherwise OTP users are silently locked out.
     */
    @Transactional
    public void sendLoginOtp(String email) {
        String normalized = email.toLowerCase();
        String code = generateCode();
        otpTokenRepository.deleteByEmail(normalized);
        OtpToken token = new OtpToken();
        token.setEmail(normalized);
        token.setCode(code);
        token.setExpiresAt(Instant.now().plusSeconds(OTP_TTL_SECONDS));
        otpTokenRepository.save(token);
        log.info("OTP generated for {}", normalized);
        boolean delivered = emailService.sendOtpEmail(normalized, code);
        if (!delivered) {
            // Remove the unused token so no valid code lingers for an undelivered mail.
            otpTokenRepository.deleteByEmail(normalized);
            throw new BusinessRuleException(
                "Could not send the verification code email. Please try again shortly or contact support.");
        }
    }

    /**
     * Verify the OTP. Returns true on success (and removes the entry so it can't be reused).
     * Returns false if the OTP is wrong, expired, or never sent.
     */
    @Transactional
    public boolean verifyOtp(String email, String otp) {
        Optional<OtpToken> opt = otpTokenRepository.findFirstByEmailOrderByExpiresAtDesc(email.toLowerCase());
        if (opt.isEmpty()) return false;
        OtpToken entry = opt.get();
        if (Instant.now().isAfter(entry.getExpiresAt())) {
            otpTokenRepository.delete(entry);
            return false;
        }
        if (!entry.getCode().equals(otp == null ? "" : otp.trim())) return false;
        otpTokenRepository.delete(entry);
        return true;
    }

    /** Clean up expired OTP tokens every 10 minutes. */
    @Scheduled(fixedDelay = 600_000)
    @Transactional
    public void purgeExpired() {
        otpTokenRepository.deleteExpired(Instant.now());
    }

    private String generateCode() {
        int bound = (int) Math.pow(10, OTP_LENGTH);
        return String.format("%0" + OTP_LENGTH + "d", RANDOM.nextInt(bound));
    }
}
