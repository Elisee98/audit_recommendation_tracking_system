package com.rra.audit.controller;

import java.util.List;

import com.rra.audit.dto.CommentRequest;
import com.rra.audit.dto.CommentResponse;
import com.rra.common.security.CurrentUser;
import com.rra.audit.service.CommentService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/comments")
public class CommentController {

    private final CommentService service;

    public CommentController(CommentService service) {
        this.service = service;
    }

    @PostMapping("/{recommendationId}")
    public ResponseEntity<CommentResponse> addComment(
            @PathVariable Long recommendationId,
            @RequestBody CommentRequest request,
            @CurrentUser String userEmail,
            @RequestHeader(value = "Authorization", required = false) String authToken) {
        return ResponseEntity.ok(service.addComment(recommendationId, request, userEmail, authToken));
    }

    @GetMapping("/{recommendationId}")
    public ResponseEntity<List<CommentResponse>> getCommentsByRecommendationId(
            @PathVariable Long recommendationId,
            @CurrentUser String userEmail,
            @RequestHeader(value = "Authorization", required = false) String authToken) {
        return ResponseEntity.ok(service.getCommentsByRecommendationId(recommendationId, userEmail, authToken));
    }

    @DeleteMapping("/{commentId}")
    public ResponseEntity<Void> deleteComment(
            @PathVariable Long commentId,
            @CurrentUser String userEmail,
            @RequestHeader(value = "Authorization", required = false) String authToken) {
        service.deleteComment(commentId, userEmail, authToken);
        return ResponseEntity.noContent().build();
    }
}