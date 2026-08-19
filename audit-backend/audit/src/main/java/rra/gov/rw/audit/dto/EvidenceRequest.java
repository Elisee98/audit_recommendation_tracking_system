package rra.gov.rw.audit.dto;

import lombok.Data;

@Data
public class EvidenceRequest {
    private Long auditRecommendationId;
    private String description; // Purpose/description of the document
}

