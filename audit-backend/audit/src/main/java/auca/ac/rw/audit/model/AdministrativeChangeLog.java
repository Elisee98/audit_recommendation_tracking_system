package auca.ac.rw.audit.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "administrative_change_logs")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class AdministrativeChangeLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "admin_user_id", nullable = false)
    private User adminUser; // The administrator who made the change

    @Column(name = "action_type", nullable = false)
    private String actionType; // USER_CREATED, USER_UPDATED, USER_DELETED, PASSWORD_RESET, DEADLINE_MODIFIED, etc.

    @Column(name = "target_type", nullable = false)
    private String targetType; // USER, RECOMMENDATION, etc.

    @Column(name = "target_id")
    private Long targetId; // ID of the target entity

    @Column(name = "target_identifier")
    private String targetIdentifier; // Email, userId, recommendationNumber, etc.

    @Column(name = "changed_at", nullable = false)
    private LocalDateTime changedAt;

    @Column(name = "field_name")
    private String fieldName;

    @Column(name = "old_value", columnDefinition = "TEXT")
    private String oldValue;

    @Column(name = "new_value", columnDefinition = "TEXT")
    private String newValue;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description; // Human-readable description of the change

    @PrePersist
    protected void onCreate() {
        if (changedAt == null) {
            changedAt = LocalDateTime.now();
        }
    }
}

