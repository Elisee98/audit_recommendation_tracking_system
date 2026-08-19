package rra.gov.rw.audit.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * API response for evidence.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EvidenceResponse {

    private Long id;
    private Long auditRecommendationId;
    /** Populated when linked to a recommendation — for display to departments and auditors. */
    private String linkedRecommendationNumber;
    private String submitterDepartment;
    private String comment;
    private String implementationActivities;
    private String personCarriedOut;
    private Boolean standalone;
    private String fileName;
    private String filePath;
    private String fileType;
    private Long fileSize;
    private String uploadedBy;
    /** Role of the uploader (e.g. DEPARTMENTAL_STAFF, INTERNAL_AUDITOR) — used to separate auditee evidence from the auditor's appendix. */
    private String uploadedByRole;
    private String description;
    private LocalDateTime uploadedAt;
}
