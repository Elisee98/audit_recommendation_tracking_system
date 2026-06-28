package auca.ac.rw.audit.repository;

import auca.ac.rw.audit.model.Evidence;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface EvidenceRepository extends JpaRepository<Evidence, Long> {
    List<Evidence> findByAuditRecommendationId(Long auditRecommendationId);
    List<Evidence> findByAuditRecommendationIdOrderByUploadedAtDesc(Long auditRecommendationId);

    long countByAuditRecommendationId(Long auditRecommendationId);

    List<Evidence> findBySubmitterDepartmentAndAuditRecommendationIdIsNullOrderByUploadedAtDesc(String submitterDepartment);

    List<Evidence> findByAuditRecommendationIdIsNullOrderByUploadedAtDesc();

    List<Evidence> findBySubmitterDepartmentOrderByUploadedAtDesc(String submitterDepartment);

    List<Evidence> findAllByOrderByUploadedAtDesc();
}

