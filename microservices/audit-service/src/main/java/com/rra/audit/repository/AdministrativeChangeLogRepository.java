package com.rra.audit.repository;

import java.util.List;

import com.rra.audit.model.AdministrativeChangeLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface AdministrativeChangeLogRepository extends JpaRepository<AdministrativeChangeLog, Long> {
    List<AdministrativeChangeLog> findByAdminUserEmailOrderByChangedAtDesc(String adminUserEmail);
    List<AdministrativeChangeLog> findByTargetTypeAndTargetIdOrderByChangedAtDesc(String targetType, Long targetId);
    List<AdministrativeChangeLog> findAllByOrderByChangedAtDesc();
}