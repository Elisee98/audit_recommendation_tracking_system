package auca.ac.rw.audit.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "department_responses")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class DepartmentResponse {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "recommendation_id", nullable = false)
    private AuditRecommendation recommendation;

    @Column(name = "implementation_activities", columnDefinition = "TEXT")
    private String implementationActivities;

    @Column(name = "person_carried_out")
    private String personCarriedOut;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "comment", columnDefinition = "TEXT")
    private String comment;

    // Parallel validation (auditor + director validate independently; director wins).
    @Enumerated(EnumType.STRING)
    @Column(name = "auditor_verdict")
    private AuditRecommendation.ImplementationStatus auditorVerdict;

    @Column(name = "auditor_comment", columnDefinition = "TEXT")
    private String auditorComment;

    @Column(name = "auditor_validated_by")
    private String auditorValidatedBy;

    @Column(name = "auditor_validated_at")
    private LocalDateTime auditorValidatedAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "director_verdict")
    private AuditRecommendation.ValidationStatus directorVerdict;

    @Column(name = "director_comment", columnDefinition = "TEXT")
    private String directorComment;

    @Column(name = "director_validated_by")
    private String directorValidatedBy;

    @Column(name = "director_validated_at")
    private LocalDateTime directorValidatedAt;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "submitted_by_user_id")
    private User submittedBy;

    @Column(name = "submitted_at")
    private LocalDateTime submittedAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private ResponseStatus status;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
        if (status == null) {
            status = ResponseStatus.DRAFT;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }

    public enum ResponseStatus {
        DRAFT,
        SUBMITTED_TO_AUDITOR,
        VALIDATED_BY_AUDITOR,
        SENT_TO_DIRECTOR,
        VALIDATED_BY_DIRECTOR,
        RETURNED_TO_DEPARTMENT
    }
}
