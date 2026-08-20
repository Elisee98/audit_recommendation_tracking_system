package rra.gov.rw.audit.config;

import rra.gov.rw.audit.model.Role;
import rra.gov.rw.audit.model.User;
import rra.gov.rw.audit.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Arrays;

/**
 * Production-safe bootstrap for the very first ADMIN account.
 *
 * <p>Only runs when ALL of the following conditions are met:
 * <ol>
 *   <li>The {@code admin-bootstrap} profile is active.</li>
 *   <li>{@code app.admin.email} and {@code app.admin.password} are non-empty.</li>
 *   <li>No ADMIN account exists yet.</li>
 * </ol>
 *
 * <p>Idempotent: never overwrites or deletes anything, never logs the password.
 *
 * <p>To bootstrap the admin account, start the application with:
 * {@code --spring.profiles.active=test-server,admin-bootstrap}
 */
@Configuration
@RequiredArgsConstructor
@Slf4j
public class AdminBootstrapInitializer {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final Environment environment;

    @Bean
    CommandLineRunner initFirstAdmin(
            @Value("${app.admin.email:}") String adminEmail,
            @Value("${app.admin.password:}") String adminPassword,
            @Value("${app.admin.user-id:}") String adminUserId) {
        return args -> {
            boolean profileActive = Arrays.asList(environment.getActiveProfiles()).contains("admin-bootstrap");
            if (!profileActive) {
                log.debug("Admin bootstrap skipped: 'admin-bootstrap' profile is not active");
                return;
            }

            String email = adminEmail == null ? "" : adminEmail.trim().toLowerCase();
            if (email.isEmpty() || adminPassword == null || adminPassword.isBlank()) {
                log.warn("Admin bootstrap skipped: ADMIN_EMAIL and ADMIN_PASSWORD must both be set");
                return;
            }

            if (!userRepository.findByRole(Role.ADMIN).isEmpty() || userRepository.existsByEmail(email)) {
                log.info("Admin bootstrap: ADMIN account already exists — skipping");
                return;
            }

            User admin = new User();
            admin.setUserId(adminUserId == null || adminUserId.isBlank() ? deriveUserId(email) : adminUserId.trim());
            admin.setEmail(email);
            admin.setPhone("0000000000");
            admin.setPassword(passwordEncoder.encode(adminPassword));
            admin.setRole(Role.ADMIN);
            admin.setDepartment(null);
            admin.setIsTempPassword(false);
            admin.setOtpEnabled(false);
            userRepository.save(admin);

            log.info("Bootstrap ADMIN account created for {}", email);
        };
    }

    private String deriveUserId(String email) {
        String prefix = email.substring(0, email.indexOf('@'));
        String cleaned = prefix.replaceAll("[^A-Za-z0-9_-]", "_");
        return cleaned.isEmpty() ? "admin" : cleaned;
    }
}
