package rra.gov.rw.audit.repository;

import rra.gov.rw.audit.model.AdministrativeChangeLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface AdministrativeChangeLogRepository extends JpaRepository<AdministrativeChangeLog, Long> {
    List<AdministrativeChangeLog> findByAdminUserIdOrderByChangedAtDesc(Long adminUserId);
    List<AdministrativeChangeLog> findByTargetTypeAndTargetIdOrderByChangedAtDesc(String targetType, Long targetId);
    List<AdministrativeChangeLog> findAllByOrderByChangedAtDesc();
}

