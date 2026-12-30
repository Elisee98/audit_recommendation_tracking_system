package com.rra.audit.repository;

import java.util.List;

import com.rra.audit.model.AuditRecommendationChangeLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface AuditRecommendationChangeLogRepository extends JpaRepository<AuditRecommendationChangeLog, Long> {
    List<AuditRecommendationChangeLog> findByRecommendationIdOrderByChangedAtDesc(Long recommendationId);
}