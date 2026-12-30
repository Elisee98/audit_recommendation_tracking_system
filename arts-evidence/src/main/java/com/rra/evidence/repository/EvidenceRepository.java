package com.rra.evidence.repository;

import java.util.List;

import com.rra.evidence.model.Evidence;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface EvidenceRepository extends JpaRepository<Evidence, Long> {

    List<Evidence> findByAuditRecommendationId(Long recommendationId);

    List<Evidence> findByUploadedBy(String email);

    List<Evidence> findByAuditRecommendationIdIsNull();

    List<Evidence> findBySubmitterDepartment(String department);
}
