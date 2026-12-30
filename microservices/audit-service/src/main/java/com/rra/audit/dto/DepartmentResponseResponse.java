package com.rra.audit.dto;

import java.time.LocalDateTime;

public class DepartmentResponseResponse {

    private Long id;
    private Long recommendationId;
    private String recommendationNumber;
    private String implementationActivities;
    private String personCarriedOut;
    private String description;
    private String comment;
    private String auditorVerdict;
    private String auditorComment;
    private String auditorValidatedBy;
    private LocalDateTime auditorValidatedAt;
    private String directorVerdict;
    private String directorComment;
    private String directorValidatedBy;
    private LocalDateTime directorValidatedAt;
    private String submittedByEmail;
    private String submittedByName;
    private LocalDateTime submittedAt;
    private String status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getRecommendationId() { return recommendationId; }
    public void setRecommendationId(Long recommendationId) { this.recommendationId = recommendationId; }

    public String getRecommendationNumber() { return recommendationNumber; }
    public void setRecommendationNumber(String recommendationNumber) { this.recommendationNumber = recommendationNumber; }

    public String getImplementationActivities() { return implementationActivities; }
    public void setImplementationActivities(String implementationActivities) { this.implementationActivities = implementationActivities; }

    public String getPersonCarriedOut() { return personCarriedOut; }
    public void setPersonCarriedOut(String personCarriedOut) { this.personCarriedOut = personCarriedOut; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getComment() { return comment; }
    public void setComment(String comment) { this.comment = comment; }

    public String getAuditorVerdict() { return auditorVerdict; }
    public void setAuditorVerdict(String auditorVerdict) { this.auditorVerdict = auditorVerdict; }

    public String getAuditorComment() { return auditorComment; }
    public void setAuditorComment(String auditorComment) { this.auditorComment = auditorComment; }

    public String getAuditorValidatedBy() { return auditorValidatedBy; }
    public void setAuditorValidatedBy(String auditorValidatedBy) { this.auditorValidatedBy = auditorValidatedBy; }

    public LocalDateTime getAuditorValidatedAt() { return auditorValidatedAt; }
    public void setAuditorValidatedAt(LocalDateTime auditorValidatedAt) { this.auditorValidatedAt = auditorValidatedAt; }

    public String getDirectorVerdict() { return directorVerdict; }
    public void setDirectorVerdict(String directorVerdict) { this.directorVerdict = directorVerdict; }

    public String getDirectorComment() { return directorComment; }
    public void setDirectorComment(String directorComment) { this.directorComment = directorComment; }

    public String getDirectorValidatedBy() { return directorValidatedBy; }
    public void setDirectorValidatedBy(String directorValidatedBy) { this.directorValidatedBy = directorValidatedBy; }

    public LocalDateTime getDirectorValidatedAt() { return directorValidatedAt; }
    public void setDirectorValidatedAt(LocalDateTime directorValidatedAt) { this.directorValidatedAt = directorValidatedAt; }

    public String getSubmittedByEmail() { return submittedByEmail; }
    public void setSubmittedByEmail(String submittedByEmail) { this.submittedByEmail = submittedByEmail; }

    public String getSubmittedByName() { return submittedByName; }
    public void setSubmittedByName(String submittedByName) { this.submittedByName = submittedByName; }

    public LocalDateTime getSubmittedAt() { return submittedAt; }
    public void setSubmittedAt(LocalDateTime submittedAt) { this.submittedAt = submittedAt; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
