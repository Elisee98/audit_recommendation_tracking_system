package com.rra.audit.dto;

import java.util.List;

public class BulkAuditRecommendationResponse {

    private List<AuditRecommendationResponse> created;
    private int totalCount;
    private int successCount;
    private int failureCount;

    public List<AuditRecommendationResponse> getCreated() { return created; }
    public void setCreated(List<AuditRecommendationResponse> created) { this.created = created; }

    public int getTotalCount() { return totalCount; }
    public void setTotalCount(int totalCount) { this.totalCount = totalCount; }

    public int getSuccessCount() { return successCount; }
    public void setSuccessCount(int successCount) { this.successCount = successCount; }

    public int getFailureCount() { return failureCount; }
    public void setFailureCount(int failureCount) { this.failureCount = failureCount; }
}
