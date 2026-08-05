package auca.ac.rw.audit.config;

import auca.ac.rw.audit.model.Department;
import auca.ac.rw.audit.model.Role;
import auca.ac.rw.audit.model.User;
import auca.ac.rw.audit.repository.DepartmentRepository;
import auca.ac.rw.audit.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;

@Profile("dev")
@Configuration
@RequiredArgsConstructor
public class DataInitializer {
    private final PasswordEncoder passwordEncoder;

    @Bean
    CommandLineRunner initDatabase(
            UserRepository userRepository,
            DepartmentRepository departmentRepository) {
        return args -> {
            if (departmentRepository.count() == 0) {
                Department cgOffice = new Department();
                cgOffice.setName("Commissioner General Office");
                cgOffice.setCode("CG_OFFICE");
                departmentRepository.save(cgOffice);

                Department dtd = new Department();
                dtd.setName("Domestic Taxes Department");
                dtd.setCode("DTD");
                departmentRepository.save(dtd);

                Department csd = new Department();
                csd.setName("Customs Services Department");
                csd.setCode("CSD");
                departmentRepository.save(csd);

                Department iaid = new Department();
                iaid.setName("Internal Audit and Integrity Department");
                iaid.setCode("IAID");
                departmentRepository.save(iaid);
            }

            if (userRepository.count() == 0) {
                User admin = new User();
                admin.setUserId("admin001");
                admin.setEmail("admin@rra.gov.rw");
                admin.setPhone("0781234567");
                admin.setPassword(passwordEncoder.encode("admin123"));
                admin.setDepartment("Internal audit and Integrity Department (IAID)");
                admin.setRole(Role.DIRECTOR_IA);
                admin.setOtpEnabled(false);
                userRepository.save(admin);
            }
        };
    }
}
