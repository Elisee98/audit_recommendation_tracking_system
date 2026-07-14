package auca.ac.rw.audit.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.SQLRestriction;

import java.time.LocalDateTime;

@Entity
@Table(name = "evidence")
@SQLRestriction("is_deleted IS NOT TRUE")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Evidence {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Null until Internal Audit creates a recommendation and links this file, or when uploaded against an existing recommendation. */
    @Column(name = "audit_recommendation_id")
    private Long auditRecommendationId;

    /** Department that submitted this file (required for standalone uploads). */
    @Column(name = "submitter_department", length = 512)
    private String submitterDepartment;

    @Column(name = "comment_text", columnDefinition = "TEXT")
    private String comment;

    @Column(name = "implementation_activities", columnDefinition = "TEXT")
    private String implementationActivities;

    @Column(name = "person_carried_out", length = 512)
    private String personCarriedOut;

    /** Null when the submission is text-only (no attachment). */
    @Column(name = "file_name")
    private String fileName;

    @Column(name = "file_path")
    private String filePath;

    @Column(name = "file_type")
    private String fileType;

    @Column(name = "file_size")
    private Long fileSize;

    @Column(name = "uploaded_by", nullable = false)
    private String uploadedBy; // Email of the user who uploaded

    @Column(name = "description", columnDefinition = "TEXT")
    private String description; // Description/purpose of the document

    @Column(name = "uploaded_at", nullable = false)
    private LocalDateTime uploadedAt;

    @Column(name = "is_deleted")
    private Boolean isDeleted = false;

    @PrePersist
    protected void onCreate() {
        if (uploadedAt == null) {
            uploadedAt = LocalDateTime.now();
        }
    }
}

