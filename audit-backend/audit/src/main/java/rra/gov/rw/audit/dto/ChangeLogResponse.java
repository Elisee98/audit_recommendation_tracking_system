package rra.gov.rw.audit.dto;

import rra.gov.rw.audit.model.AuditRecommendationChangeLog;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ChangeLogResponse {
    private Long id;
    private Long recommendationId;
    private String changedByEmail;
    private String changedByName;
    private LocalDateTime changedAt;
    private String changeType;
    private String fieldName;
    private String oldValue;
    private String newValue;
    private String justification;
}

