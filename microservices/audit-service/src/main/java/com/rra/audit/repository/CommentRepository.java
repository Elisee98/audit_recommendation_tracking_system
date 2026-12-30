package com.rra.audit.repository;

import java.util.List;

import com.rra.audit.model.Comment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface CommentRepository extends JpaRepository<Comment, Long> {
    List<Comment> findByAuditRecommendationId(Long auditRecommendationId);
    List<Comment> findByAuditRecommendationIdOrderByCreatedAtDesc(Long auditRecommendationId);
}