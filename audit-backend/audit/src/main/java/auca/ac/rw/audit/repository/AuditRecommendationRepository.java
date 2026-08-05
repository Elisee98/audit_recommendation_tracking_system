package auca.ac.rw.audit.repository;

import auca.ac.rw.audit.model.AuditRecommendation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AuditRecommendationRepository extends JpaRepository<AuditRecommendation, Long> {
    Optional<AuditRecommendation> findByRecommendationNumber(String recommendationNumber);
    
    List<AuditRecommendation> findByImplementationStatus(AuditRecommendation.ImplementationStatus status);
    
    List<AuditRecommendation> findByRecommendationType(AuditRecommendation.RecommendationType type);
    
    @Query("SELECT COUNT(a) FROM AuditRecommendation a")
    Long countAll();
    
    @Query("SELECT COUNT(a) FROM AuditRecommendation a WHERE a.implementationStatus = :status")
    Long countByImplementationStatus(AuditRecommendation.ImplementationStatus status);
    
    @Query("SELECT COUNT(a) FROM AuditRecommendation a WHERE a.uploadedAt IS NOT NULL")
    Long countUploaded();
    
    @Query("SELECT COUNT(a) FROM AuditRecommendation a WHERE a.submittedAt IS NOT NULL")
    Long countSubmitted();
    
    @Query("SELECT COUNT(a) FROM AuditRecommendation a WHERE a.validatedAt IS NOT NULL")
    Long countValidated();
    
    List<AuditRecommendation> findByResponsibleDepartment(String department);

    List<AuditRecommendation> findByResponsibleDepartmentAndDispatchedAtIsNotNull(String department);

    boolean existsByResponsibleDepartmentAndDispatchedAtIsNotNull(String department);
    
    @Query("SELECT COUNT(a) FROM AuditRecommendation a WHERE a.responsibleDepartment = :department")
    Long countByResponsibleDepartment(String department);
    
    @Query("SELECT COUNT(a) FROM AuditRecommendation a WHERE a.implementationStatus = :status AND a.responsibleDepartment = :department")
    Long countByImplementationStatusAndResponsibleDepartment(AuditRecommendation.ImplementationStatus status, String department);
    
    @Query("SELECT COUNT(a) FROM AuditRecommendation a WHERE a.uploadedAt IS NOT NULL AND a.responsibleDepartment = :department")
    Long countUploadedByDepartment(String department);
    
    @Query("SELECT COUNT(a) FROM AuditRecommendation a WHERE a.submittedAt IS NOT NULL AND a.responsibleDepartment = :department")
    Long countSubmittedByDepartment(String department);
    
    @Query("SELECT COUNT(a) FROM AuditRecommendation a WHERE a.validatedAt IS NOT NULL AND a.responsibleDepartment = :department")
    Long countValidatedByDepartment(String department);
}

