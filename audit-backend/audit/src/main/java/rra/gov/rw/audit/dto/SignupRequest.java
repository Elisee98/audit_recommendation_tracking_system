package rra.gov.rw.audit.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class SignupRequest {
    @NotBlank(message = "User ID is required")
    @Pattern(regexp = "^[a-zA-Z0-9_\\-]+$", message = "User ID must contain only letters, digits, underscores, or hyphens")
    @Size(min = 3, max = 50, message = "User ID must be between 3 and 50 characters")
    private String userId;

    @NotBlank(message = "Email is required")
    @Email(message = "Email should be valid")
    private String email;

    @NotBlank(message = "Phone number is required")
    @Pattern(regexp = "^07\\d{8}$", message = "Phone number must start with 07 and be 10 digits")
    private String phone;

    @NotBlank(message = "Password is required")
    @Pattern(
        regexp = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d).{8,}$",
        message = "Password must be at least 8 characters and include an uppercase letter, a lowercase letter, and a number"
    )
    private String password;

    private String department; // Optional - Department/Division/Unit

    private String requestedRole; // Optional - null/absent means DEPARTMENTAL_STAFF flow
}

