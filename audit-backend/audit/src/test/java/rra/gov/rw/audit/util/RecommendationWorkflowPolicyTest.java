package rra.gov.rw.audit.util;

import rra.gov.rw.audit.model.AuditRecommendation;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RecommendationWorkflowPolicyTest {

    private AuditRecommendation dispatched(AuditRecommendation.WorkflowStatus workflow) {
        AuditRecommendation recommendation = new AuditRecommendation();
        recommendation.setDispatchedAt(LocalDateTime.now());
        recommendation.setWorkflowStatus(workflow);
        recommendation.setImplementationStatus(AuditRecommendation.ImplementationStatus.PENDING);
        return recommendation;
    }

    @Test
    void partialAndNotImplementedAllowAnotherEvidenceCycle() {
        AuditRecommendation recommendation = dispatched(AuditRecommendation.WorkflowStatus.RETURNED_BY_DIRECTOR);
        recommendation.setValidationStatus(AuditRecommendation.ValidationStatus.PARTIALLY_IMPLEMENTED);
        assertTrue(RecommendationWorkflowPolicy.canDepartmentRespond(recommendation));

        recommendation.setValidationStatus(AuditRecommendation.ValidationStatus.NOT_IMPLEMENTED);
        assertTrue(RecommendationWorkflowPolicy.canDepartmentRespond(recommendation));
    }

    @Test
    void terminalOutcomesNeverAllowMoreEvidence() {
        AuditRecommendation recommendation = dispatched(AuditRecommendation.WorkflowStatus.VALIDATED_BY_DIRECTOR);
        recommendation.setValidationStatus(AuditRecommendation.ValidationStatus.FULLY_IMPLEMENTED);
        assertFalse(RecommendationWorkflowPolicy.canDepartmentRespond(recommendation));

        recommendation.setValidationStatus(AuditRecommendation.ValidationStatus.NOT_APPLICABLE);
        assertFalse(RecommendationWorkflowPolicy.canDepartmentRespond(recommendation));

        recommendation.setValidationStatus(AuditRecommendation.ValidationStatus.BEYOND_RRA_MANAGEMENT_CONTROL);
        assertFalse(RecommendationWorkflowPolicy.canDepartmentRespond(recommendation));
    }

    @Test
    void activeValidationBlocksDuplicateResubmission() {
        AuditRecommendation recommendation = dispatched(AuditRecommendation.WorkflowStatus.SUBMITTED_FOR_VALIDATION);
        assertFalse(RecommendationWorkflowPolicy.canDepartmentRespond(recommendation));

        recommendation.setWorkflowStatus(AuditRecommendation.WorkflowStatus.PROPOSED_TO_DIRECTOR);
        assertFalse(RecommendationWorkflowPolicy.canDepartmentRespond(recommendation));
    }
}
