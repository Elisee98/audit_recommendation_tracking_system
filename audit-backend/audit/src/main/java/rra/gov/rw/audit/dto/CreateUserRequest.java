package rra.gov.rw.audit.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class CreateUserRequest {
    @NotBlank(message = "User ID is required")
    @Pattern(regexp = "^[a-zA-Z0-9_\\-]+$", message = "User ID must contain only letters, digits, underscores, or hyphens")
    @Size(min = 3, max = 50, message = "User ID must be between 3 and 50 characters")
    private String userId;

    @NotBlank(message = "Email is required")
    @Email(message = "Invalid email format")
    private String email;

    @NotBlank(message = "Phone is required")
    private String phone;

    private String password; // Optional initial password. When blank, the backend generates a temporary password and emails it.

    @NotBlank(message = "Department is required")
    private String department;

    @NotNull(message = "Role is required")
    private String role; // Role enum as string
}

