package com.rra.audit.service;

import java.util.List;
import java.util.stream.Collectors;

import com.rra.audit.dto.CommentRequest;
import com.rra.audit.dto.CommentResponse;
import com.rra.audit.exception.BusinessRuleException;
import com.rra.audit.exception.ResourceNotFoundException;
import com.rra.audit.model.AuditRecommendation;
import com.rra.audit.model.Comment;
import com.rra.audit.model.UserInfo;
import com.rra.audit.repository.AuditRecommendationRepository;
import com.rra.audit.repository.CommentRepository;
import com.rra.audit.util.PermissionUtil;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class CommentService {

    private final CommentRepository commentRepository;
    private final AuditRecommendationRepository auditRecommendationRepository;
    private final CurrentUserContext currentUserContext;

    public CommentService(CommentRepository commentRepository,
                          AuditRecommendationRepository auditRecommendationRepository,
                          CurrentUserContext currentUserContext) {
        this.commentRepository = commentRepository;
        this.auditRecommendationRepository = auditRecommendationRepository;
        this.currentUserContext = currentUserContext;
    }

    public CommentResponse addComment(Long recommendationId, CommentRequest request,
                                      String userEmail, String authToken) {
        AuditRecommendation recommendation = auditRecommendationRepository.findById(recommendationId)
                .orElseThrow(() -> new ResourceNotFoundException("Recommendation not found"));

        UserInfo user = currentUserContext.requireUser(userEmail, authToken);

        if (!PermissionUtil.canViewRecommendation(user, recommendation)) {
            throw new BusinessRuleException("You do not have permission to comment on this recommendation");
        }

        Comment comment = new Comment();
        comment.setAuditRecommendationId(recommendationId);
        comment.setCommentText(request.getCommentText());
        comment.setCommentedBy(user.getEmail());
        comment.setCommenterName(user.getUserId());
        comment.setCommenterRole(user.getRole() != null ? user.getRole().name() : null);

        comment = commentRepository.save(comment);

        return mapToResponse(comment);
    }

    @Transactional(readOnly = true)
    public List<CommentResponse> getCommentsByRecommendationId(Long recommendationId, String userEmail, String authToken) {
        UserInfo user = currentUserContext.requireUser(userEmail, authToken);

        AuditRecommendation recommendation = auditRecommendationRepository.findById(recommendationId)
                .orElseThrow(() -> new ResourceNotFoundException("Recommendation not found"));

        if (!PermissionUtil.canViewRecommendation(user, recommendation)) {
            throw new BusinessRuleException("You do not have permission to view comments on this recommendation");
        }

        return commentRepository.findByAuditRecommendationIdOrderByCreatedAtDesc(recommendationId)
                .stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    public void deleteComment(Long commentId, String userEmail, String authToken) {
        Comment comment = commentRepository.findById(commentId)
                .orElseThrow(() -> new ResourceNotFoundException("Comment not found"));

        UserInfo user = currentUserContext.requireUser(userEmail, authToken);

        if (!comment.getCommentedBy().equals(userEmail)
                && !PermissionUtil.canEditAnyRecommendation(user)) {
            throw new BusinessRuleException("You do not have permission to delete this comment");
        }

        comment.setIsDeleted(true);
        commentRepository.save(comment);
    }

    private CommentResponse mapToResponse(Comment comment) {
        CommentResponse res = new CommentResponse();
        res.setId(comment.getId());
        res.setAuditRecommendationId(comment.getAuditRecommendationId());
        res.setCommentText(comment.getCommentText());
        res.setCommentedBy(comment.getCommentedBy());
        res.setCommenterName(comment.getCommenterName());
        res.setCommenterRole(comment.getCommenterRole());
        res.setCreatedAt(comment.getCreatedAt());
        return res;
    }
}