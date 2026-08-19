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
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * Production-safe bootstrap for the very first ADMIN account.
 *
 * Runs on every startup regardless of profile, but only acts when all of the
 * {@code app.admin.*} properties are set AND no ADMIN account exists yet.
 * Idempotent: never overwrites or deletes anything, never logs the password.
 *
 * Intended as the out-of-band provisioning path for a real deployment; the
 * broken {@code create_admin.sql} is not used. ADMIN user-created accounts use
 * the normal (temp-password) provisioning flow.
 */
@Configuration
@RequiredArgsConstructor
@Slf4j
public class AdminBootstrapInitializer {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Bean
    CommandLineRunner initFirstAdmin(
            @Value("${app.admin.email:}") String adminEmail,
            @Value("${app.admin.password:}") String adminPassword,
            @Value("${app.admin.user-id:}") String adminUserId) {
        return args -> {
            String email = adminEmail == null ? "" : adminEmail.trim().toLowerCase();
            if (email.isEmpty() || adminPassword == null || adminPassword.isBlank()) {
                return; // no bootstrap credentials configured — nothing to do
            }

            if (!userRepository.findByRole(Role.ADMIN).isEmpty() || userRepository.existsByEmail(email)) {
                return; // idempotent: an ADMIN already exists, or the email is already taken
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
