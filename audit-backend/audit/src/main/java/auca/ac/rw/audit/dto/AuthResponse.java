package auca.ac.rw.audit.dto;

import auca.ac.rw.audit.model.Role;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class AuthResponse {
    private Long id;
    private String userId;
    private String email;
    private String phone;
    private String department;
    private Role role;
    private String message;
    private Boolean isTempPassword;
}

