package rra.gov.rw.audit.dto;

import rra.gov.rw.audit.model.Role;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class AuthResponse {
    private Long id;
    private String userId;
    private String email;
    private String phone;
    private String department;
    private Role role;
    private String message;
    private Boolean isTempPassword;
    private String token;

    /** True when this auditor is an ADMIN-delegated backup signup approver. */
    private Boolean signupApprovalDelegated;

    /** Backward-compatible constructor used by AuthService (no token — caller sets it). */
    public AuthResponse(Long id, String userId, String email, String phone,
                        String department, Role role, String message, Boolean isTempPassword) {
        this.id = id;
        this.userId = userId;
        this.email = email;
        this.phone = phone;
        this.department = department;
        this.role = role;
        this.message = message;
        this.isTempPassword = isTempPassword;
    }
}
