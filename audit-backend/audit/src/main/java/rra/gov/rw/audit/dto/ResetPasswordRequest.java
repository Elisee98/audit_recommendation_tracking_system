package rra.gov.rw.audit.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class ResetPasswordRequest {
    /**
     * One-time verification code emailed to the account. Required for
     * unauthenticated resets; ignored when the caller is authenticated as the
     * same account (e.g. changing a temporary password).
     */
    private String otp;

    @NotBlank(message = "New password is required")
    private String newPassword;
    
    @NotBlank(message = "Confirm password is required")
    private String confirmPassword;
}