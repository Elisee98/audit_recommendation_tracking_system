package auca.ac.rw.audit.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DepartmentResponseResponse {
    private Long id;
    private Long recommendationId;
    private String implementationActivities;
    private String personCarriedOut;
    private String description;
    private String comment;
    private String submittedByEmail;
    private String submittedByName;
    private LocalDateTime submittedAt;
    private String status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private String auditorVerdict;
    private String auditorComment;
    private String auditorValidatedBy;
    private LocalDateTime auditorValidatedAt;
    private String directorVerdict;
    private String directorComment;
    private String directorValidatedBy;
    private LocalDateTime directorValidatedAt;
}
