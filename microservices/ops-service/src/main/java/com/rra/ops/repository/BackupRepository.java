package com.rra.ops.repository;

import java.util.List;

import com.rra.ops.model.Backup;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface BackupRepository extends JpaRepository<Backup, Long> {

    List<Backup> findAllByOrderByCreatedAtDesc();
}