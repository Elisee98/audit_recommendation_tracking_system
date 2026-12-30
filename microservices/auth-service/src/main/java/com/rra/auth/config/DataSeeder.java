package com.rra.auth.config;

import com.rra.auth.audit.AuditLogger;
import com.rra.auth.model.User;
import com.rra.auth.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

/**
 * Seeds a bootstrap ADMIN account when the user table is empty so the user
 * management API is reachable on a fresh database. Mirrors the monolith's
 * ADMIN bootstrap (OTP disabled, configured password, no department).
 */
@Component
@Order(10)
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
    @Transactional
    public void run(String... args) {
        if (userRepository.count() > 0) {
            if (adminPassword == null || adminPassword.isBlank()) {
                log.warn("Bootstrap ADMIN skipped: APP_SEED_ADMIN_PASSWORD is not set; user table is not empty");
            }
            return;
        }

        String email = adminEmail == null ? "" : adminEmail.trim().toLowerCase();
        String userId = adminUserId == null ? "" : adminUserId.trim();
        if (email.isEmpty() || adminPassword == null || adminPassword.isBlank()) {
            log.warn("Bootstrap ADMIN skipped: APP_SEED_ADMIN_EMAIL and APP_SEED_ADMIN_PASSWORD must both be set");
            return;
        }
        if (userId.isEmpty()) {
            log.warn("Bootstrap ADMIN skipped: APP_SEED_ADMIN_USER_ID must not be blank");
            return;
        }

        Optional<User> existingByEmail = userRepository.findByEmailIgnoreCase(email);
        Optional<User> existingByUserId = userRepository.findByUserId(userId);
        if (existingByEmail.isPresent() || existingByUserId.isPresent()) {
            log.warn("Bootstrap ADMIN skipped: user with email {} or userId {} already exists", email, userId);
            return;
        }

        User admin = new User();
        admin.setUserId(userId);
        admin.setEmail(email);
        admin.setFullName("Bootstrap Administrator");
        admin.setPhone("0000000000");
        admin.setPassword(passwordEncoder.encode(adminPassword));
        admin.setRole(User.Role.ADMIN);
        admin.setIsTempPassword(false);
        admin.setOtpEnabled(false);
        admin.setIsDeleted(false);

        User saved;
        try {
            saved = userRepository.save(admin);
        } catch (DataIntegrityViolationException e) {
            log.warn("Bootstrap ADMIN skipped: concurrent insert or constraint violation for email {} userId {}: {}",
                    email, userId, e.getMessage());
            return;
        }

        Long savedId = saved.getId() != null ? saved.getId() : admin.getId();
        auditLogger.record(null, email, "USER_CREATED", "USER",
                String.valueOf(savedId), AuditLogger.OUTCOME_SUCCESS,
                "bootstrap ADMIN seeded");

        log.info("Seeded bootstrap ADMIN account {}", email);
    }
}
