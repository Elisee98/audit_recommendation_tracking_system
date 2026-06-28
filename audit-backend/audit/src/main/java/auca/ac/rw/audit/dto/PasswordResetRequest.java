package auca.ac.rw.audit.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class PasswordResetRequest {
    @NotBlank(message = "New password is required")
    private String newPassword;
    
    private String reason; // Reason for password reset (optional, for logging)
}

