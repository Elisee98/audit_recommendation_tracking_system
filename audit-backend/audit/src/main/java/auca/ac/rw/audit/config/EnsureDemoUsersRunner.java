package auca.ac.rw.audit.config;

import auca.ac.rw.audit.model.Role;
import auca.ac.rw.audit.model.User;
import auca.ac.rw.audit.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * Creates known demo accounts when missing so QMS / auditor logins work out of the box.
 * Does not overwrite existing users (no password reset on every restart).
 * <p>
 * Default password for all demo accounts (only set on first creation): {@code Test1234!}
 */
@Profile("dev")
@Configuration
@RequiredArgsConstructor
@Slf4j
public class EnsureDemoUsersRunner {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    private static final String IAID_DEPT    = "Internal audit and Integrity Department (IAID)";
    private static final String FINANCE_DEPT = "Finance Department (FIND)";
    private static final String CG_DEPT      = "Commissioner General Office (CG Office)";

    @Bean
    ApplicationRunner ensureQmsAndAuditorDemoUsers() {
        return (ApplicationArguments args) -> {
            // ---- Audit (IA/EA) track ----
            createIfMissing("kezacardine09@gmail.com",           "auditor001",    "0780000003", "Test1234!", Role.INTERNAL_AUDITOR,      IAID_DEPT);
            createIfMissing("kezacardine09+director@gmail.com",  "directorIa001", "0780000004", "Test1234!", Role.DIRECTOR_IA,            IAID_DEPT);
            createIfMissing("kezacardine09+qmsauditor@gmail.com","qmsAuditor001", "0780000001", "Test1234!", Role.QMS_AUDITOR,             IAID_DEPT);
            createIfMissing("kezacardine09+qmsleader@gmail.com", "qmsLeader001",  "0780000002", "Test1234!", Role.TEAM_LEADER_QMS,         IAID_DEPT);
            createIfMissing("kezacardine09+focal@gmail.com",     "focal001",      "0780000005", "Test1234!", Role.DEPARTMENTAL_STAFF,      FINANCE_DEPT);
            createIfMissing("kezacardine09+cg@gmail.com",        "cg001",         "0780000006", "Test1234!", Role.COMMISSIONER_GENERAL,    CG_DEPT);
        };
    }

    private void createIfMissing(
            String email,
            String userId,
            String phone,
            String plainPassword,
            Role role,
            String department
    ) {
        if (userRepository.findByEmailIgnoreCase(email).isPresent()
                || userRepository.findByUserId(userId).isPresent()) {
            return;
        }
        User u = new User();
        u.setUserId(userId);
        u.setEmail(email.toLowerCase());
        u.setPhone(phone);
        u.setPassword(passwordEncoder.encode(plainPassword));
        u.setDepartment(department);
        u.setRole(role);
        u.setIsTempPassword(false);
        userRepository.save(u);
        log.info("Created demo user: {} ({})", email, role);
    }
}
