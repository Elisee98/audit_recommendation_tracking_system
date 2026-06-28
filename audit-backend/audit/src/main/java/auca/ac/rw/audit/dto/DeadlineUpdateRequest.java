package auca.ac.rw.audit.dto;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class DeadlineUpdateRequest {
    @NotNull(message = "Deadline date is required")
    private LocalDate deadline;
    
    private String reason; // Reason for deadline modification (optional, for logging)
}

