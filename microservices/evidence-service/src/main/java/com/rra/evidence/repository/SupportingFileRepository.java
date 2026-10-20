package com.rra.evidence.repository;

import java.util.List;

import com.rra.evidence.model.SupportingFile;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SupportingFileRepository extends JpaRepository<SupportingFile, Long> {
    List<SupportingFile> findByRecommendationIdOrderByUploadedAtDesc(Long recommendationId);
}
