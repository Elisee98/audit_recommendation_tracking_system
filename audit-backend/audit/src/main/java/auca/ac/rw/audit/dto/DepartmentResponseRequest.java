package auca.ac.rw.audit.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class DepartmentResponseRequest {
    private String implementationActivities;

    private String personCarriedOut;

    private String description;

    private String comment;
}
