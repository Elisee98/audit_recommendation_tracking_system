package com.rra.audit.dto;

public class ReassignRecommendationRequest {

    private String targetDepartment;
    private String reason;

    public String getTargetDepartment() { return targetDepartment; }
    public void setTargetDepartment(String targetDepartment) { this.targetDepartment = targetDepartment; }

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
