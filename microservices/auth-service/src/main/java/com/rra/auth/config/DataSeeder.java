package com.rra.auth.config;

import com.rra.auth.audit.AuditLogger;
import com.rra.auth.model.User;
import com.rra.auth.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Seeds a bootstrap ADMIN account when the user table is empty so the user
 * management API is reachable on a fresh database. Mirrors the monolith's
 * ADMIN bootstrap (OTP disabled, configured password, no department).
 */
@Component
public class DataSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditLogger auditLogger;

    @Value("${app.seed.admin.email:admin@rra.gov.rw}")
    private String adminEmail;

    /** No default: a committed fallback password is a credential leak. Blank disables seeding. */
    @Value("${app.seed.admin.password:}")
    private String adminPassword;

    @Value("${app.seed.admin.user-id:admin}")
    private String adminUserId;

    public DataSeeder(UserRepository userRepository, PasswordEncoder passwordEncoder, AuditLogger auditLogger) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.auditLogger = auditLogger;
    }

    @Override
    public void run(String... args) {
        if (userRepository.count() > 0) {
            return;
        }

        String email = adminEmail == null ? "" : adminEmail.trim().toLowerCase();
        if (email.isEmpty() || adminPassword == null || adminPassword.isBlank()) {
            log.warn("Bootstrap ADMIN skipped: APP_SEED_ADMIN_EMAIL and APP_SEED_ADMIN_PASSWORD must both be set");
            return;
        }

        User admin = new User();
        admin.setUserId(adminUserId);
        admin.setEmail(email);
        admin.setPhone("0000000000");
        admin.setPassword(passwordEncoder.encode(adminPassword));
        admin.setRole(User.Role.ADMIN);
        admin.setIsTempPassword(false);
        admin.setOtpEnabled(false);
        admin.setIsDeleted(false);
        userRepository.save(admin);

        auditLogger.record(null, email, "USER_CREATED", "USER",
                String.valueOf(admin.getId()), AuditLogger.OUTCOME_SUCCESS,
                "bootstrap ADMIN seeded");

        log.info("Seeded bootstrap ADMIN account {}", email);
    }
}