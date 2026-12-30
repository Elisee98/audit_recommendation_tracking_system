package com.rra.report.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.LinkedHashMap;
import java.util.Map;

public class StatsResponse {

    private long total;
    private long pending;
    private long completed;

    private long open;
    private long inProgress;
    private long fullyImplemented;
    private long notImplemented;
    private long overdue;
    private long uploaded;
    private long submitted;
    private long validated;
    private Map<String, Long> byDepartment = new LinkedHashMap<>();
    private Map<String, Long> byWorkflowStatus = new LinkedHashMap<>();

    public long getTotal() { return total; }
    public void setTotal(long total) { this.total = total; }

    @JsonProperty("totalRecommendations")
    public long getTotalRecommendations() { return total; }

    public long getOpen() { return open; }
    public void setOpen(long open) { this.open = open; }

    public long getInProgress() { return inProgress; }
    public void setInProgress(long inProgress) { this.inProgress = inProgress; }

    public long getFullyImplemented() { return fullyImplemented; }
    public void setFullyImplemented(long fullyImplemented) { this.fullyImplemented = fullyImplemented; }

    @JsonProperty("pending")
    public long getPending() { return pending; }

    public void setPending(long pending) { this.pending = pending; }

    @JsonProperty("completed")
    public long getCompleted() { return completed; }

    public void setCompleted(long completed) { this.completed = completed; }

    public long getNotImplemented() { return notImplemented; }
    public void setNotImplemented(long notImplemented) { this.notImplemented = notImplemented; }

    public long getOverdue() { return overdue; }
    public void setOverdue(long overdue) { this.overdue = overdue; }

    public long getUploaded() { return uploaded; }
    public void setUploaded(long uploaded) { this.uploaded = uploaded; }
    public long getSubmitted() { return submitted; }
    public void setSubmitted(long submitted) { this.submitted = submitted; }
    public long getValidated() { return validated; }
    public void setValidated(long validated) { this.validated = validated; }

    public Map<String, Long> getByDepartment() { return byDepartment; }
    public void setByDepartment(Map<String, Long> byDepartment) { this.byDepartment = byDepartment; }

    public Map<String, Long> getByWorkflowStatus() { return byWorkflowStatus; }
    public void setByWorkflowStatus(Map<String, Long> byWorkflowStatus) { this.byWorkflowStatus = byWorkflowStatus; }
}