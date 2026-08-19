package rra.gov.rw.audit.dto;

import rra.gov.rw.audit.model.Role;
import lombok.Data;

@Data
public class UserUpdateRequest {
    private String userId;
    private String email;
    private String phone;
    private String department;
    private Role role;
    private String password; // Optional - only if updating password
}

