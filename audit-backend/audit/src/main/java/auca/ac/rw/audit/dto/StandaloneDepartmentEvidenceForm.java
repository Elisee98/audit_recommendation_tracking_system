package auca.ac.rw.audit.dto;

import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Non-file fields for POST /api/evidence/department/upload (multipart).
 */
@Data
@NoArgsConstructor
public class StandaloneDepartmentEvidenceForm {
    private String implementationActivities;
    private String personCarriedOut;
    private String description;
    private String comment;
    /**
     * Routing track for notifications: "IA" → Internal Audit team, "QMS" → QMS team.
     * Defaults to notifying all audit roles when null/blank.
     */
    private String track;
}
