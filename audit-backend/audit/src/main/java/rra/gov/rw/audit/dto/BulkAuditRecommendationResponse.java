package rra.gov.rw.audit.dto;

import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
public class BulkAuditRecommendationResponse {
    private int totalCreated;
    private List<AuditRecommendationResponse> createdRecommendations;
    private List<String> errors;
    
    public BulkAuditRecommendationResponse(int totalCreated, List<AuditRecommendationResponse> createdRecommendations, List<String> errors) {
        this.totalCreated = totalCreated;
        this.createdRecommendations = createdRecommendations;
        this.errors = errors;
    }
}
