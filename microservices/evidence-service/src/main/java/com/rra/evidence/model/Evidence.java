package com.rra.evidence.model;

import java.time.LocalDateTime;

import jakarta.persistence.*;
import org.hibernate.annotations.SQLRestriction;

@Entity
@Table(name = "evidence")
@SQLRestriction("is_deleted IS NOT TRUE")
public class Evidence {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long auditRecommendationId;

    @Column(length = 512)
    private String submitterDepartment;

    @Column(columnDefinition = "TEXT")
    private String comment;

    @Column(columnDefinition = "TEXT")
    private String implementationActivities;

    @Column(length = 512)
    private String personCarriedOut;

    private String fileName;

    private String filePath;

    private String fileType;

    private Long fileSize;

    @Column(nullable = false)
    private String uploadedBy;
    /** Role of the uploader at upload time, used to group auditee vs auditor files. */
    @Column(length = 64)
    private String uploadedByRole;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(nullable = false)
    private LocalDateTime uploadedAt;

    @Column(nullable = false)
    private Boolean isDeleted = false;

    @PrePersist
    protected void onCreate() {
        uploadedAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getAuditRecommendationId() { return auditRecommendationId; }
    public void setAuditRecommendationId(Long auditRecommendationId) { this.auditRecommendationId = auditRecommendationId; }

    public String getSubmitterDepartment() { return submitterDepartment; }
    public void setSubmitterDepartment(String submitterDepartment) { this.submitterDepartment = submitterDepartment; }

    public String getComment() { return comment; }
    public void setComment(String comment) { this.comment = comment; }

    public String getImplementationActivities() { return implementationActivities; }
    public void setImplementationActivities(String implementationActivities) { this.implementationActivities = implementationActivities; }

    public String getPersonCarriedOut() { return personCarriedOut; }
    public void setPersonCarriedOut(String personCarriedOut) { this.personCarriedOut = personCarriedOut; }

    public String getFileName() { return fileName; }
    public void setFileName(String fileName) { this.fileName = fileName; }

    public String getFilePath() { return filePath; }
    public void setFilePath(String filePath) { this.filePath = filePath; }

    public String getFileType() { return fileType; }
    public void setFileType(String fileType) { this.fileType = fileType; }

    public Long getFileSize() { return fileSize; }
    public void setFileSize(Long fileSize) { this.fileSize = fileSize; }

    public String getUploadedBy() { return uploadedBy; }
    public void setUploadedBy(String uploadedBy) { this.uploadedBy = uploadedBy; }
    public String getUploadedByRole() { return uploadedByRole; }
    public void setUploadedByRole(String uploadedByRole) { this.uploadedByRole = uploadedByRole; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public LocalDateTime getUploadedAt() { return uploadedAt; }
    public void setUploadedAt(LocalDateTime uploadedAt) { this.uploadedAt = uploadedAt; }

    public Boolean getIsDeleted() { return isDeleted; }
    public void setIsDeleted(Boolean isDeleted) { this.isDeleted = isDeleted; }
}
