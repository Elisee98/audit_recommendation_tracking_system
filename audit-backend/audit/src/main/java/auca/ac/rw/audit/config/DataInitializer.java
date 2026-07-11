package auca.ac.rw.audit.config;

import auca.ac.rw.audit.model.AuditRecommendation;
import auca.ac.rw.audit.model.Department;
import auca.ac.rw.audit.model.Role;
import auca.ac.rw.audit.model.User;
import auca.ac.rw.audit.repository.AuditRecommendationRepository;
import auca.ac.rw.audit.repository.DepartmentRepository;
import auca.ac.rw.audit.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;

@Profile("dev")
@Configuration
@RequiredArgsConstructor
public class DataInitializer {
    private final PasswordEncoder passwordEncoder;

    @Bean
    CommandLineRunner initDatabase(
            UserRepository userRepository,
            DepartmentRepository departmentRepository,
            AuditRecommendationRepository auditRecommendationRepository) {
        return args -> {
            // Only initialize if database is empty
            if (departmentRepository.count() == 0) {
                // Create sample departments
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

                // Create a sample user if none exists
                if (userRepository.count() == 0) {
                    User admin = new User();
                    admin.setUserId("admin001");
                    admin.setEmail("admin@rra.gov.rw");
                    admin.setPhone("0781234567");
                    admin.setPassword(passwordEncoder.encode("admin123"));
                    admin.setDepartment("Internal audit and Integrity Department (IAID)");
                    admin.setRole(Role.INTERNAL_AUDITOR);
                    userRepository.save(admin);

                    // Create sample audit recommendations
                    AuditRecommendation rec1 = new AuditRecommendation();
                    rec1.setRecommendationNumber("REC-2024-001");
                    rec1.setAuditTeam("Internal Audit Team A");
                    rec1.setAuditType("Financial Audit");
                    rec1.setReportTitle("Annual Financial Audit Report 2024");
                    rec1.setReportScope("Financial records and transactions for FY 2023-2024");
                    rec1.setFindingTitle("Inadequate Documentation of Expenditures");
                    rec1.setDescription("Sample finding description: Some expenditures lack proper documentation and approval signatures.");
                    rec1.setRecommendation("Sample recommendation text: Implement stricter documentation requirements and approval processes.");
                    rec1.setRecommendationType(AuditRecommendation.RecommendationType.IA);
                    rec1.setCorrectiveActions("Action plan to address the recommendation: Review and update documentation procedures.");
                    rec1.setImplementationTimeline("3 months");
                    rec1.setDeadline(LocalDate.now().plusDays(30));
                    rec1.setResponsibleDepartment("Commissioner General Office");
                    rec1.setResponsibleDepartmentEntity(cgOffice);
                    rec1.setImplementationStatus(AuditRecommendation.ImplementationStatus.PENDING);
                    rec1.setWorkflowStatus(AuditRecommendation.WorkflowStatus.DRAFT);
                    rec1.setActivities(Arrays.asList("Review current documentation process", "Develop new procedures", "Train staff"));
                    rec1.setUploadedBy(admin);
                    rec1.setUploadedAt(LocalDateTime.now());
                    auditRecommendationRepository.save(rec1);

                    AuditRecommendation rec2 = new AuditRecommendation();
                    rec2.setRecommendationNumber("REC-2024-002");
                    rec2.setAuditTeam("External Audit Team B");
                    rec2.setAuditType("Compliance Audit");
                    rec2.setReportTitle("External Compliance Audit Report 2024");
                    rec2.setReportScope("Compliance with tax regulations and procedures");
                    rec2.setFindingTitle("Non-compliance with Tax Collection Procedures");
                    rec2.setDescription("Another finding description: Some tax collection procedures are not being followed consistently.");
                    rec2.setRecommendation("Another recommendation: Ensure all staff are trained and procedures are strictly followed.");
                    rec2.setRecommendationType(AuditRecommendation.RecommendationType.EA);
                    rec2.setCorrectiveActions("Action plan: Conduct training sessions and implement monitoring system.");
                    rec2.setImplementationTimeline("2 months");
                    rec2.setDeadline(LocalDate.now().plusDays(15));
                    rec2.setResponsibleDepartment("Domestic Taxes Department");
                    rec2.setResponsibleDepartmentEntity(dtd);
                    rec2.setImplementationStatus(AuditRecommendation.ImplementationStatus.IN_PROGRESS);
                    rec2.setWorkflowStatus(AuditRecommendation.WorkflowStatus.ASSIGNED_TO_STAFF);
                    rec2.setAssignedFocalPerson("John Doe");
                    rec2.setActivities(Arrays.asList("Schedule training sessions", "Develop monitoring checklist"));
                    rec2.setUploadedBy(admin);
                    rec2.setUploadedAt(LocalDateTime.now());
                    rec2.setSubmittedAt(LocalDateTime.now().minusDays(5));
                    auditRecommendationRepository.save(rec2);

                    AuditRecommendation rec3 = new AuditRecommendation();
                    rec3.setRecommendationNumber("REC-2024-003");
                    rec3.setAuditTeam("QMS Internal Team C");
                    rec3.setAuditType("Quality Management System Audit");
                    rec3.setReportTitle("QMS Internal Audit Report 2024");
                    rec3.setReportScope("Quality management processes and documentation");
                    rec3.setFindingTitle("Incomplete Quality Documentation");
                    rec3.setDescription("Third finding: Some quality processes are not fully documented.");
                    rec3.setRecommendation("Third recommendation: Complete documentation for all quality processes.");
                    rec3.setRecommendationType(AuditRecommendation.RecommendationType.QMS_IA);
                    rec3.setCorrectiveActions("Action plan: Document all processes and update quality manual.");
                    rec3.setImplementationTimeline("1 month");
                    rec3.setDeadline(LocalDate.now().minusDays(10));
                    rec3.setResponsibleDepartment("Customs Services Department");
                    rec3.setResponsibleDepartmentEntity(csd);
                    rec3.setImplementationStatus(AuditRecommendation.ImplementationStatus.FULLY_IMPLEMENTED);
                    rec3.setWorkflowStatus(AuditRecommendation.WorkflowStatus.VALIDATED_BY_DIRECTOR);
                    rec3.setValidationStatus(AuditRecommendation.ValidationStatus.FULLY_IMPLEMENTED);
                    rec3.setActivities(Arrays.asList("Review existing documentation", "Complete missing documentation", "Update quality manual"));
                    rec3.setUploadedBy(admin);
                    rec3.setUploadedAt(LocalDateTime.now().minusDays(20));
                    rec3.setSubmittedAt(LocalDateTime.now().minusDays(15));
                    rec3.setValidatedAt(LocalDateTime.now().minusDays(5));
                    rec3.setValidatedBy(admin);
                    auditRecommendationRepository.save(rec3);
                }
            }
        };
    }
}