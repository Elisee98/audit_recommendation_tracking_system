package auca.ac.rw.audit.config;

import auca.ac.rw.audit.model.Department;
import auca.ac.rw.audit.repository.DepartmentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

@Profile("dev")
@Configuration
@RequiredArgsConstructor
public class DataInitializer {

    @Bean
    CommandLineRunner initDatabase(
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
        };
    }
}
