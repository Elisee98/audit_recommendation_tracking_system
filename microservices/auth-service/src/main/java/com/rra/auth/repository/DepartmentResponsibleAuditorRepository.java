package com.rra.auth.repository;

import java.util.List;
import java.util.Optional;
import com.rra.auth.model.DepartmentResponsibleAuditor;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DepartmentResponsibleAuditorRepository extends JpaRepository<DepartmentResponsibleAuditor, Long> {
    List<DepartmentResponsibleAuditor> findByDepartmentIgnoreCaseAndActiveTrue(String department);
    Optional<DepartmentResponsibleAuditor> findByDepartmentIgnoreCaseAndAuditorEmailIgnoreCase(String department, String email);
    /** Every active assignment, for the admin dashboard in a single call. */
    List<DepartmentResponsibleAuditor> findByActiveTrueOrderByDepartmentAsc();
}
