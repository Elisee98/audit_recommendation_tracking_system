package rra.gov.rw.audit.controller;

import rra.gov.rw.audit.dto.CommentRequest;
import rra.gov.rw.audit.dto.CommentResponse;
import rra.gov.rw.audit.service.CommentService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import rra.gov.rw.audit.security.CurrentUser;

import java.util.List;

@RestController
@RequestMapping("/api/comments")
@RequiredArgsConstructor
public class CommentController {
    private final CommentService commentService;
    
    @PostMapping("/{recommendationId}")
    public ResponseEntity<CommentResponse> addComment(
            @PathVariable Long recommendationId,
            @RequestBody CommentRequest request,
            @CurrentUser String userEmail) {
        CommentResponse response = commentService.addComment(recommendationId, request, userEmail);
        return ResponseEntity.ok(response);
    }
    
    @GetMapping("/{recommendationId}")
    public ResponseEntity<List<CommentResponse>> getCommentsByRecommendationId(
            @PathVariable Long recommendationId,
            @CurrentUser String userEmail) {
        List<CommentResponse> comments = commentService.getCommentsByRecommendationId(recommendationId, userEmail);
        return ResponseEntity.ok(comments);
    }
    
    @DeleteMapping("/{commentId}")
    public ResponseEntity<Void> deleteComment(
            @PathVariable Long commentId,
            @CurrentUser String userEmail) {
        commentService.deleteComment(commentId, userEmail);
        return ResponseEntity.noContent().build();
    }
}

