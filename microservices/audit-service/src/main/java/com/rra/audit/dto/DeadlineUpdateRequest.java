package com.rra.audit.dto;

import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;

public class DeadlineUpdateRequest {

    @NotNull
    private LocalDate deadline;

    private String reason;

    public LocalDate getDeadline() { return deadline; }
    public void setDeadline(LocalDate deadline) { this.deadline = deadline; }

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
