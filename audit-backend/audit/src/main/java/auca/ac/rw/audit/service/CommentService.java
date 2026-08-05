package auca.ac.rw.audit.service;

import auca.ac.rw.audit.dto.CommentRequest;
import auca.ac.rw.audit.dto.CommentResponse;
import auca.ac.rw.audit.model.AuditRecommendation;
import auca.ac.rw.audit.model.Comment;
import auca.ac.rw.audit.model.User;
import auca.ac.rw.audit.repository.AuditRecommendationRepository;
import auca.ac.rw.audit.repository.CommentRepository;
import auca.ac.rw.audit.repository.UserRepository;
import auca.ac.rw.audit.util.PermissionUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CommentService {
    private final CommentRepository commentRepository;
    private final AuditRecommendationRepository auditRecommendationRepository;
    private final UserRepository userRepository;
    
    @Transactional
    public CommentResponse addComment(Long recommendationId, CommentRequest request, String userEmail) {
        // Validate recommendation exists
        AuditRecommendation recommendation = auditRecommendationRepository.findById(recommendationId)
                .orElseThrow(() -> new RuntimeException("Recommendation not found"));
        
        // Get user and validate permissions
        User user = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new RuntimeException("User not found"));
        
        if (!PermissionUtil.canViewRecommendation(user, recommendation)) {
            throw new RuntimeException("You do not have permission to comment on this recommendation");
        }
        
        Comment comment = new Comment();
        comment.setAuditRecommendationId(recommendationId);
        comment.setCommentText(request.getCommentText());
        comment.setCommentedBy(userEmail);
        comment.setCommenterName(user.getUserId()); // Using userId as name
        comment.setCommenterRole(user.getRole().name());
        
        comment = commentRepository.save(comment);
        
        return mapToResponse(comment);
    }
    
    @Transactional(readOnly = true)
    public List<CommentResponse> getCommentsByRecommendationId(Long recommendationId, String userEmail) {
        // Get user and validate permissions
        User user = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new RuntimeException("User not found"));

        AuditRecommendation recommendation = auditRecommendationRepository.findById(recommendationId)
                .orElseThrow(() -> new RuntimeException("Recommendation not found"));

        if (!PermissionUtil.canViewRecommendation(user, recommendation)) {
            throw new RuntimeException("You do not have permission to view comments on this recommendation");
        }

        return commentRepository.findByAuditRecommendationIdOrderByCreatedAtDesc(recommendationId)
                .stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }
    
    @Transactional
    public void deleteComment(Long commentId, String userEmail) {
        Comment comment = commentRepository.findById(commentId)
                .orElseThrow(() -> new RuntimeException("Comment not found"));
        
        User user = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new RuntimeException("User not found"));
        
        // Only allow deletion by commenter or admin roles
        if (!comment.getCommentedBy().equals(userEmail) && 
            !PermissionUtil.canEditAnyRecommendation(user)) {
            throw new RuntimeException("You do not have permission to delete this comment");
        }
        
        comment.setIsDeleted(true);
        commentRepository.save(comment);
    }
    
    private CommentResponse mapToResponse(Comment comment) {
        return CommentResponse.builder()
                .id(comment.getId())
                .auditRecommendationId(comment.getAuditRecommendationId())
                .commentText(comment.getCommentText())
                .commentedBy(comment.getCommentedBy())
                .commenterName(comment.getCommenterName())
                .commenterRole(comment.getCommenterRole())
                .createdAt(comment.getCreatedAt())
                .build();
    }
}

