package auca.ac.rw.audit.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class LoginRequest {
    @NotBlank(message = "Email or User ID is required")
    private String email; // This field will accept both email and userId

    @NotBlank(message = "Password is required")
    private String password;
}

