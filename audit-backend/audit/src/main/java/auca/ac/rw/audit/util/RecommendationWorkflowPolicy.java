package auca.ac.rw.audit.util;

import auca.ac.rw.audit.model.AuditRecommendation;

/** Shared auditee evidence/resubmission rules. */
public final class RecommendationWorkflowPolicy {

    private RecommendationWorkflowPolicy() {
    }

    public static boolean isTerminalOutcome(AuditRecommendation.ValidationStatus status) {
        return status == AuditRecommendation.ValidationStatus.FULLY_IMPLEMENTED
                || status == AuditRecommendation.ValidationStatus.NOT_APPLICABLE
                || status == AuditRecommendation.ValidationStatus.BEYOND_RRA_MANAGEMENT_CONTROL;
    }

    public static boolean canDepartmentRespond(AuditRecommendation recommendation) {
        if (recommendation == null || recommendation.getDispatchedAt() == null) {
            return false;
        }

        AuditRecommendation.ValidationStatus validation = recommendation.getValidationStatus();
        if (isTerminalOutcome(validation)) {
            return false;
        }

        AuditRecommendation.WorkflowStatus workflow = recommendation.getWorkflowStatus();
        if (workflow == AuditRecommendation.WorkflowStatus.SUBMITTED_FOR_VALIDATION
                || workflow == AuditRecommendation.WorkflowStatus.AUDITOR_VALIDATED
                || workflow == AuditRecommendation.WorkflowStatus.PROPOSED_TO_DIRECTOR
                || workflow == AuditRecommendation.WorkflowStatus.RETURNED_TO_AUDITOR) {
            return false;
        }
        if (workflow == AuditRecommendation.WorkflowStatus.VALIDATED_BY_DIRECTOR
                && validation == null) {
            return false;
        }

        // Partial and not implemented are explicitly follow-up outcomes. This also
        // handles older data that still has VALIDATED_BY_DIRECTOR as its workflow.
        if (validation == AuditRecommendation.ValidationStatus.PARTIALLY_IMPLEMENTED
                || validation == AuditRecommendation.ValidationStatus.NOT_IMPLEMENTED) {
            return true;
        }

        AuditRecommendation.ImplementationStatus implementation = recommendation.getImplementationStatus();
        return implementation != AuditRecommendation.ImplementationStatus.FULLY_IMPLEMENTED
                && implementation != AuditRecommendation.ImplementationStatus.NOT_APPLICABLE
                && implementation != AuditRecommendation.ImplementationStatus.BEYOND_RRA_MANAGEMENT_CONTROL;
    }
}
