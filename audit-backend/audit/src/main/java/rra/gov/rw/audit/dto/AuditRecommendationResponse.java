package rra.gov.rw.audit.dto;

import rra.gov.rw.audit.model.AuditRecommendation;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AuditRecommendationResponse {
    private Long id;
    private String recommendationNumber;
    private Long parentRecommendationId;
    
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
    private String recommendationType;
    private String category;
    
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
    
    // Activities
    private List<String> activities;
    
    // Assignment Information
    private String assignedFocalPerson;
    private String assignedImplementingStaff;
    private String validationAuditor;
    
    // Workflow
    private String workflowStatus;
    private String validationStatus;
    private String directorComment;
    private String auditorReturnComment;
    private String validatedByName;

    // Implementation status justification
    private String implementationStatusJustification;

    // Timestamps
    private LocalDateTime uploadedAt;
    private LocalDateTime submittedAt;
    private LocalDateTime dispatchedAt;
    private LocalDateTime validatedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

