package com.rra.auth.audit;

import java.util.List;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface AuditLogRepository extends JpaRepository<AuditLogEntry, Long> {

    List<AuditLogEntry> findByActionOrderByTimestampDesc(String action, Pageable pageable);

    List<AuditLogEntry> findByActorEmailOrderByTimestampDesc(String actorEmail, Pageable pageable);

    List<AuditLogEntry> findByActionAndActorEmailOrderByTimestampDesc(String action, String actorEmail,
                                                                     Pageable pageable);

    List<AuditLogEntry> findAllByOrderByTimestampDesc(Pageable pageable);
}