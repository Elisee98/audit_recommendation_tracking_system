package auca.ac.rw.audit.repository;

import auca.ac.rw.audit.model.Backup;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface BackupRepository extends JpaRepository<Backup, Long> {
    List<Backup> findByStatusOrderByCreatedAtDesc(Backup.BackupStatus status);
    List<Backup> findByBackupTypeOrderByCreatedAtDesc(Backup.BackupType backupType);
    Optional<Backup> findByBackupFileName(String backupFileName);
    List<Backup> findAllByOrderByCreatedAtDesc();
}

