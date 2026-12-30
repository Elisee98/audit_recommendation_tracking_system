package com.rra.audit.repository;

import java.util.List;
import java.util.Optional;

import com.rra.audit.model.AuditRecommendation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
    public interface AuditRecommendationRepository extends JpaRepository<AuditRecommendation, Long> {

        Optional<AuditRecommendation> findByRecommendationNumber(String recommendationNumber);

        Optional<AuditRecommendation> findByCreateRequestKey(String createRequestKey);

        List<AuditRecommendation> findByResponsibleDepartment(String department);

        List<AuditRecommendation> findByResponsibleDepartmentAndDispatchedAtIsNotNull(String department);

        List<AuditRecommendation> findByDispatchedAtIsNotNull();

        List<AuditRecommendation> findByUploadedByUserEmail(String email);

        List<AuditRecommendation> findByWorkflowStatus(AuditRecommendation.WorkflowStatus status);

        boolean existsByRecommendationNumber(String recommendationNumber);
    }
