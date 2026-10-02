package com.rra.report.repository;

import java.util.List;

import com.rra.report.model.GeneratedReport;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface ReportRepository extends JpaRepository<GeneratedReport, Long> {

    List<GeneratedReport> findByGeneratedByOrderByGeneratedAtDesc(String email);

    List<GeneratedReport> findByFormatOrderByGeneratedAtDesc(String format);
}