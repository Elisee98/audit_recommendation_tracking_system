package auca.ac.rw.audit.dto;

import java.time.LocalDateTime;

/**
 * API response for evidence. Plain Java (no Lombok) so IDEs parse reliably without Lombok annotation processing.
 */
public final class EvidenceResponse {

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

    private EvidenceResponse() {
    }

    public static Builder builder() {
        return new Builder();
    }

    public Long getId() {
        return id;
    }

    public Long getAuditRecommendationId() {
        return auditRecommendationId;
    }

    public String getLinkedRecommendationNumber() {
        return linkedRecommendationNumber;
    }

    public String getSubmitterDepartment() {
        return submitterDepartment;
    }

    public String getComment() {
        return comment;
    }

    public String getImplementationActivities() {
        return implementationActivities;
    }

    public String getPersonCarriedOut() {
        return personCarriedOut;
    }

    public Boolean getStandalone() {
        return standalone;
    }

    public String getFileName() {
        return fileName;
    }

    public String getFilePath() {
        return filePath;
    }

    public String getFileType() {
        return fileType;
    }

    public Long getFileSize() {
        return fileSize;
    }

    public String getUploadedBy() {
        return uploadedBy;
    }

    public String getUploadedByRole() {
        return uploadedByRole;
    }

    public String getDescription() {
        return description;
    }

    public LocalDateTime getUploadedAt() {
        return uploadedAt;
    }

    public static final class Builder {
        private Long id;
        private Long auditRecommendationId;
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
        private String uploadedByRole;
        private String description;
        private LocalDateTime uploadedAt;

        private Builder() {
        }

        public Builder id(Long id) {
            this.id = id;
            return this;
        }

        public Builder auditRecommendationId(Long auditRecommendationId) {
            this.auditRecommendationId = auditRecommendationId;
            return this;
        }

        public Builder linkedRecommendationNumber(String linkedRecommendationNumber) {
            this.linkedRecommendationNumber = linkedRecommendationNumber;
            return this;
        }

        public Builder submitterDepartment(String submitterDepartment) {
            this.submitterDepartment = submitterDepartment;
            return this;
        }

        public Builder comment(String comment) {
            this.comment = comment;
            return this;
        }

        public Builder implementationActivities(String implementationActivities) {
            this.implementationActivities = implementationActivities;
            return this;
        }

        public Builder personCarriedOut(String personCarriedOut) {
            this.personCarriedOut = personCarriedOut;
            return this;
        }

        public Builder standalone(Boolean standalone) {
            this.standalone = standalone;
            return this;
        }

        public Builder fileName(String fileName) {
            this.fileName = fileName;
            return this;
        }

        public Builder filePath(String filePath) {
            this.filePath = filePath;
            return this;
        }

        public Builder fileType(String fileType) {
            this.fileType = fileType;
            return this;
        }

        public Builder fileSize(Long fileSize) {
            this.fileSize = fileSize;
            return this;
        }

        public Builder uploadedBy(String uploadedBy) {
            this.uploadedBy = uploadedBy;
            return this;
        }

        public Builder uploadedByRole(String uploadedByRole) {
            this.uploadedByRole = uploadedByRole;
            return this;
        }

        public Builder description(String description) {
            this.description = description;
            return this;
        }

        public Builder uploadedAt(LocalDateTime uploadedAt) {
            this.uploadedAt = uploadedAt;
            return this;
        }

        public EvidenceResponse build() {
            EvidenceResponse r = new EvidenceResponse();
            r.id = this.id;
            r.auditRecommendationId = this.auditRecommendationId;
            r.linkedRecommendationNumber = this.linkedRecommendationNumber;
            r.submitterDepartment = this.submitterDepartment;
            r.comment = this.comment;
            r.implementationActivities = this.implementationActivities;
            r.personCarriedOut = this.personCarriedOut;
            r.standalone = this.standalone;
            r.fileName = this.fileName;
            r.filePath = this.filePath;
            r.fileType = this.fileType;
            r.fileSize = this.fileSize;
            r.uploadedBy = this.uploadedBy;
            r.uploadedByRole = this.uploadedByRole;
            r.description = this.description;
            r.uploadedAt = this.uploadedAt;
            return r;
        }
    }
}

