package rra.gov.rw.audit.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ReassignRecommendationRequest {
    private String targetDepartment;
    private String reason;
}
