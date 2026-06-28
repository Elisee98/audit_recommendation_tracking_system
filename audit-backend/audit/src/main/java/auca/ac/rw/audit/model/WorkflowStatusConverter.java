package auca.ac.rw.audit.model;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

@Converter
public class WorkflowStatusConverter implements AttributeConverter<AuditRecommendation.WorkflowStatus, String> {

    @Override
    public String convertToDatabaseColumn(AuditRecommendation.WorkflowStatus status) {
        return status == null ? null : status.name();
    }

    @Override
    public AuditRecommendation.WorkflowStatus convertToEntityAttribute(String dbValue) {
        if (dbValue == null || dbValue.isBlank()) {
            return AuditRecommendation.WorkflowStatus.DRAFT;
        }

        String normalized = dbValue.trim().toUpperCase();
        if ("SENT_TO_DIRECTOR".equals(normalized)) {
            return AuditRecommendation.WorkflowStatus.PROPOSED_TO_DIRECTOR;
        }

        try {
            return AuditRecommendation.WorkflowStatus.valueOf(normalized);
        } catch (IllegalArgumentException ex) {
            return AuditRecommendation.WorkflowStatus.DRAFT;
        }
    }
}
