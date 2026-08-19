package rra.gov.rw.audit.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class WorkflowUpdateRequest {
    private String workflowStatus;
    private String validationStatus;
    private String focalPerson;
    private String implementingStaff;
    private String validationAuditor;
    private String comment;
}

