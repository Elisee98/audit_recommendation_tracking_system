package auca.ac.rw.audit.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class AuditRecommendationRequest {
    // Basic Information
    private String auditTeam;

    private String auditType;

    private String auditEngagementTitle;

    private String reportTitle;

    private String reportScope;

    // Finding and Recommendation
    private String findingTitle;

    private String description;

    private String recommendation;

    private String recommendationDetail;

    private String recommendationType; // IA, EA, QMS/IA, QMS/EA

    private String category; // Optional category field

    // Implementation Details
    private String correctiveActions;
    private String implementationTimeline;
    private LocalDate deadline;
    private LocalDate initialDeadline;
    private LocalDate actualImplementationDate;
    private String responsibleDepartment;
    private String responsibleDivision;
    private String responsibleUnit;
    private String responsibleStaff;
    private String implementationStatus;
    private String auditorFollowUp;

    // Justification when auditors change implementation status
    private String implementationStatusJustification;

    // Activities
    private List<String> activities;

    // Assignment Information
    private String focalPerson;
    private String implementingStaff;
    private String validationAuditor;

    // Workflow
    private String workflowStatus;
    private String validationStatus;

    /** Optional standalone evidence IDs to link; must match responsibleDepartment. */
    private List<Long> linkedEvidenceIds;
}

