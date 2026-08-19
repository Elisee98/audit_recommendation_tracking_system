package rra.gov.rw.audit.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class DashboardStatsResponse {
    private Long totalRecommendations;
    private Long pending;
    private Long inProgress;
    private Long completed;
    private Long overdue;
    private Long uploaded;
    private Long submitted;
    private Long validated;
}

