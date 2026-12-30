package com.rra.report.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** Inclusive reporting-period window for the Summary Matrix. */
public class SummaryMatrixPeriod {

    private LocalDate dateFrom;
    private LocalDate dateTo;
    private String label;

    public SummaryMatrixPeriod() {}

    public SummaryMatrixPeriod(LocalDate dateFrom, LocalDate dateTo, String label) {
        this.dateFrom = dateFrom;
        this.dateTo = dateTo;
        this.label = label;
    }

    public LocalDate getDateFrom() { return dateFrom; }
    public void setDateFrom(LocalDate dateFrom) { this.dateFrom = dateFrom; }

    public LocalDate getDateTo() { return dateTo; }
    public void setDateTo(LocalDate dateTo) { this.dateTo = dateTo; }

    public String getLabel() { return label; }
    public void setLabel(String label) { this.label = label; }

    /** Canonical record date — mirrors matchesDate: createdAt, else uploadedAt. */
    public static LocalDate recordDate(AuditRecommendationProjection r) {
        LocalDateTime created = r.getCreatedAt();
        if (created != null) return created.toLocalDate();
        LocalDateTime uploaded = r.getUploadedAt();
        if (uploaded != null) return uploaded.toLocalDate();
        return null;
    }
}
