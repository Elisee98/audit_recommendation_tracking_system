package com.rra.audit.dto;

import java.util.List;

public class BulkAuditRecommendationRequest {

    private List<AuditRecommendationRequest> recommendations;

    public List<AuditRecommendationRequest> getRecommendations() { return recommendations; }
    public void setRecommendations(List<AuditRecommendationRequest> recommendations) { this.recommendations = recommendations; }
}
