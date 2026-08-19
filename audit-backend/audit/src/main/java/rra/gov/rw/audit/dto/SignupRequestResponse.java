package rra.gov.rw.audit.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SignupRequestResponse {
    private Long id;
    private String userId;
    private String email;
    private String phone;
    private String department;
    private String requestedRole;
    private String status;
    private String rejectionReason;
    private LocalDateTime createdAt;
}
