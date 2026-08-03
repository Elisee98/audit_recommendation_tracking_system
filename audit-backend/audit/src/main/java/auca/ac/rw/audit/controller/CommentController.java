package auca.ac.rw.audit.controller;

import auca.ac.rw.audit.dto.CommentRequest;
import auca.ac.rw.audit.dto.CommentResponse;
import auca.ac.rw.audit.service.CommentService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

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
            @RequestHeader(value = "X-User-Email", required = false) String userEmail) {
        CommentResponse response = commentService.addComment(recommendationId, request, userEmail);
        return ResponseEntity.ok(response);
    }
    
    @GetMapping("/{recommendationId}")
    public ResponseEntity<List<CommentResponse>> getCommentsByRecommendationId(
            @PathVariable Long recommendationId,
            @RequestHeader(value = "X-User-Email", required = false) String userEmail) {
        List<CommentResponse> comments = commentService.getCommentsByRecommendationId(recommendationId, userEmail);
        return ResponseEntity.ok(comments);
    }
    
    @DeleteMapping("/{commentId}")
    public ResponseEntity<Void> deleteComment(
            @PathVariable Long commentId,
            @RequestHeader(value = "X-User-Email", required = false) String userEmail) {
        commentService.deleteComment(commentId, userEmail);
        return ResponseEntity.noContent().build();
    }
}

