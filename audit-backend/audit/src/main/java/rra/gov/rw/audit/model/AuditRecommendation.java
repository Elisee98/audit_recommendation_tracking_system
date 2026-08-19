package rra.gov.rw.audit.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.SQLRestriction;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "audit_recommendations")
@SQLRestriction("is_deleted IS NOT TRUE")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class AuditRecommendation {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "recommendation_number", unique = true)
    private String recommendationNumber;

    // Basic Information
    @Column(name = "audit_team", nullable = false)
    private String auditTeam;

    @Column(name = "audit_type", nullable = false)
    private String auditType;

    @Column(name = "audit_engagement_title", columnDefinition = "TEXT")
    private String auditEngagementTitle;

    @Column(name = "report_title", nullable = false, columnDefinition = "TEXT")
    private String reportTitle;

    @Column(name = "report_scope", columnDefinition = "TEXT")
    private String reportScope;

    // Finding and Recommendation
    @Column(name = "finding_title", nullable = false)
    private String findingTitle;

    @Column(name = "finding_description", nullable = false, columnDefinition = "TEXT")
    private String findingDescription;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "recommendation", nullable = false, columnDefinition = "TEXT")
    private String recommendation;

    @Column(name = "recommendation_detail", columnDefinition = "TEXT")
    private String recommendationDetail;

    @Enumerated(EnumType.STRING)
    @Column(name = "recommendation_type", nullable = false)
    private RecommendationType recommendationType;

    @Column(name = "category")
    private String category;

    // Implementation Details
    @Column(name = "corrective_actions", columnDefinition = "TEXT")
    private String correctiveActions;

    @Column(name = "implementation_timeline")
    private String implementationTimeline;

    @Column(name = "deadline")
    private LocalDate deadline;

    @Column(name = "initial_deadline")
    private LocalDate initialDeadline;

    @Column(name = "actual_implementation_date")
    private LocalDate actualImplementationDate;

    @Column(name = "responsible_department")
    private String responsibleDepartment;

    @Column(name = "responsible_division")
    private String responsibleDivision;

    @Column(name = "responsible_unit")
    private String responsibleUnit;

    @Column(name = "responsible_staff")
    private String responsibleStaff;

    @Enumerated(EnumType.STRING)
    @Column(name = "implementation_status", nullable = false)
    private ImplementationStatus implementationStatus;

    @Column(name = "implementation_status_justification", columnDefinition = "TEXT")
    private String implementationStatusJustification;

    @Column(name = "auditor_follow_up")
    private String auditorFollowUp;

    // Activities
    @ElementCollection
    @CollectionTable(name = "recommendation_activities", joinColumns = @JoinColumn(name = "recommendation_id"))
    @Column(name = "activity")
    private List<String> activities = new ArrayList<>();

    // Assignment Information
    @Column(name = "assigned_focal_person")
    private String assignedFocalPerson;

    @Column(name = "assigned_implementing_staff")
    private String assignedImplementingStaff;

    @Column(name = "validation_auditor")
    private String validationAuditor;

    // Workflow Status
    @Convert(converter = WorkflowStatusConverter.class)
    @Column(name = "workflow_status", nullable = false)
    private WorkflowStatus workflowStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "validation_status")
    private ValidationStatus validationStatus;

    @Column(name = "director_comment", columnDefinition = "TEXT")
    private String directorComment;

    @Column(name = "auditor_return_comment", columnDefinition = "TEXT")
    private String auditorReturnComment;

    @Column(name = "is_deleted")
    private Boolean isDeleted = false;

    @Column(name = "status", nullable = false)
    private String status;

    // Reassignment: set when this recommendation was cloned from a director-validated
    // recommendation and reassigned to another department (linked instance).
    @Column(name = "parent_recommendation_id")
    private Long parentRecommendationId;

    // Relationships
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "responsible_department_id")
    private Department responsibleDepartmentEntity;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "uploaded_by_user_id")
    private User uploadedBy;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "validated_by_user_id")
    private User validatedBy;

    // Timestamps
    @Column(name = "uploaded_at")
    private LocalDateTime uploadedAt;

    @Column(name = "submitted_at")
    private LocalDateTime submittedAt;

    /** Set when the director dispatches this recommendation to the responsible department. */
    @Column(name = "dispatched_at")
    private LocalDateTime dispatchedAt;

    @Column(name = "validated_at")
    private LocalDateTime validatedAt;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
        if (uploadedAt == null) {
            uploadedAt = LocalDateTime.now();
        }
        if (workflowStatus == null) {
            workflowStatus = WorkflowStatus.DRAFT;
        }
        if (implementationStatus == null) {
            implementationStatus = ImplementationStatus.PENDING;
        }
        if (recommendationNumber == null) {
            recommendationNumber = generateRecommendationNumber();
        }
        // Category should be set by the service layer before saving
        // The database has a check constraint that restricts allowed values
        // If findingDescription is not set, use description as fallback
        if (findingDescription == null && description != null) {
            findingDescription = description;
        }
        // Ensure findingDescription is never null (required by database)
        if (findingDescription == null) {
            findingDescription = ""; // Default empty string
        }
        // Set default status if not provided
        // Note: Must match audit_recommendations_status_check constraint
        // Common values: PENDING, OPEN, CLOSED, RESOLVED, NEW
        // The service layer should normalize this, but as a fallback:
        if (status == null || status.trim().isEmpty()) {
            status = "PENDING"; // Default status (must match database constraint)
        }
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }

    private String generateRecommendationNumber() {
        return "AR-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }

    public enum RecommendationType {
        IA("Internal Audit (IA)"),
        EA("External Audit (EA)"),
        QMS_IA("QMS/Internal (QMS/IA)"),
        QMS_EA("QMS/External (QMS/EA)");

        private final String label;

        RecommendationType(String label) {
            this.label = label;
        }

        public String getLabel() {
            return label;
        }

        public static RecommendationType fromString(String value) {
            if (value == null) return IA;
            String v = value.trim().toUpperCase();
            switch (v) {
                case "IA": return IA;
                case "EA": return EA;
                case "QMS/IA":
                case "QMS_IA": return QMS_IA;
                case "QMS/EA":
                case "QMS_EA": return QMS_EA;
                default:
                    // Accept any enum-name form (e.g. "QMS_IA") robustly.
                    try {
                        return RecommendationType.valueOf(v.replace("/", "_"));
                    } catch (IllegalArgumentException e) {
                        return IA;
                    }
            }
        }
    }

    public enum ImplementationStatus {
        PENDING,
        IN_PROGRESS,
        PARTIALLY_IMPLEMENTED,
        FULLY_IMPLEMENTED,
        NOT_IMPLEMENTED,
        NOT_APPLICABLE,
        BEYOND_RRA_MANAGEMENT_CONTROL
    }

    public enum WorkflowStatus {
        DRAFT,
        PENDING_DISPATCH,
        ASSIGNED_TO_FOCAL_PERSON,
        ASSIGNED_TO_STAFF,
        RETURNED_TO_FOCAL_PERSON,
        SUBMITTED_FOR_VALIDATION,
        RETURNED_BY_AUDITOR,
        RETURNED_BY_DIRECTOR,
        AUDITOR_VALIDATED,
        PROPOSED_TO_DIRECTOR,
        RETURNED_TO_AUDITOR,
        VALIDATED_BY_DIRECTOR
    }

    public enum ValidationStatus {
        FULLY_IMPLEMENTED,
        PARTIALLY_IMPLEMENTED,
        NOT_IMPLEMENTED,
        NOT_APPLICABLE,
        BEYOND_RRA_MANAGEMENT_CONTROL
    }
}
