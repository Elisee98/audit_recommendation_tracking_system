package rra.gov.rw.audit.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class RejectSignupRequestRequest {
    @NotBlank(message = "Rejection reason is required")
    private String reason;
}
