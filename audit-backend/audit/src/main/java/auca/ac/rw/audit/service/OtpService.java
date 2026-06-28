package auca.ac.rw.audit.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;

@Service
@RequiredArgsConstructor
@Slf4j
public class OtpService {

    private final EmailService emailService;

    private static final int    OTP_LENGTH      = 6;
    private static final long   OTP_TTL_SECONDS = 300; // 5 minutes
    private static final SecureRandom RANDOM    = new SecureRandom();

    private record OtpEntry(String code, Instant expiresAt) {}

    private final ConcurrentHashMap<String, OtpEntry> store = new ConcurrentHashMap<>();

    /** Generate and send an OTP to the given email. Replaces any existing pending OTP. */
    public void sendLoginOtp(String email) {
        String code = generateCode();
        store.put(email.toLowerCase(), new OtpEntry(code, Instant.now().plusSeconds(OTP_TTL_SECONDS)));
        log.info("OTP generated for {}", email);
        emailService.sendOtpEmail(email, code);
    }

    /**
     * Verify the OTP. Returns true on success (and removes the entry so it can't be reused).
     * Returns false if the OTP is wrong, expired, or never sent.
     */
    public boolean verifyOtp(String email, String otp) {
        OtpEntry entry = store.get(email.toLowerCase());
        if (entry == null) return false;
        if (Instant.now().isAfter(entry.expiresAt())) {
            store.remove(email.toLowerCase());
            return false;
        }
        if (!entry.code().equals(otp == null ? "" : otp.trim())) return false;
        store.remove(email.toLowerCase());
        return true;
    }

    private String generateCode() {
        int bound = (int) Math.pow(10, OTP_LENGTH);
        return String.format("%0" + OTP_LENGTH + "d", RANDOM.nextInt(bound));
    }
}
