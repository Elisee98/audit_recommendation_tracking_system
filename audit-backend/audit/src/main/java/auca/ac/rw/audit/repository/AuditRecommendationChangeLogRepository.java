package auca.ac.rw.audit.repository;

import auca.ac.rw.audit.model.AuditRecommendationChangeLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface AuditRecommendationChangeLogRepository extends JpaRepository<AuditRecommendationChangeLog, Long> {
    List<AuditRecommendationChangeLog> findByRecommendationIdOrderByChangedAtDesc(Long recommendationId);
}


