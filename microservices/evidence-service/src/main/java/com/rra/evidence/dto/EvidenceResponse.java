package com.rra.evidence.dto;

public class EvidenceResponse {

    private Long id;
    private Long auditRecommendationId;
    private String submitterDepartment;
    private String comment;
    private String implementationActivities;
    private String personCarriedOut;
    private String fileName;
    private String fileType;
    private Long fileSize;
    private String uploadedBy;
    private String uploadedByRole;
    private String description;
    private String uploadedAt;
    private Boolean standalone;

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

    public String getUploadedAt() { return uploadedAt; }
    public void setUploadedAt(String uploadedAt) { this.uploadedAt = uploadedAt; }

    public Boolean getStandalone() { return standalone; }
    public void setStandalone(Boolean standalone) { this.standalone = standalone; }
}
