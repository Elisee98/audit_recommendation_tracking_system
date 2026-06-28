package auca.ac.rw.audit.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CommentResponse {
    private Long id;
    private Long auditRecommendationId;
    private String commentText;
    private String commentedBy;
    private String commenterName;
    private String commenterRole;
    private LocalDateTime createdAt;
}

