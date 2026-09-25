package com.rra.audit.dto;

import java.time.LocalDateTime;

public class CommentResponse {

    private Long id;
    private Long auditRecommendationId;
    private String commentText;
    private String commentedBy;
    private String commenterName;
    private String commenterRole;
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getAuditRecommendationId() { return auditRecommendationId; }
    public void setAuditRecommendationId(Long auditRecommendationId) { this.auditRecommendationId = auditRecommendationId; }

    public String getCommentText() { return commentText; }
    public void setCommentText(String commentText) { this.commentText = commentText; }

    public String getCommentedBy() { return commentedBy; }
    public void setCommentedBy(String commentedBy) { this.commentedBy = commentedBy; }

    public String getCommenterName() { return commenterName; }
    public void setCommenterName(String commenterName) { this.commenterName = commenterName; }

    public String getCommenterRole() { return commenterRole; }
    public void setCommenterRole(String commenterRole) { this.commenterRole = commenterRole; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
