package com.rra.report.dto;

public record DashboardTrendPoint(
        String period,
        long created,
        long pending,
        long inProgress,
        long completed,
        long overdue,
        double closureRate) {
}