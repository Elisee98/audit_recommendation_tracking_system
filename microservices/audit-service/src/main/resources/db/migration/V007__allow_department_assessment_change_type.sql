-- Allows DEPARTMENT_ASSESSMENT_CHANGED in the recommendation change log, which is
-- recorded when the responsible department updates its own implementation
-- assessment on (re)submitting an evidence response.
--
-- The change_type check constraint predates the microservices split: it was
-- inherited from the monolith's baseline schema, so it lives in databases that
-- were baselined by Flyway while V001..V003 never mentioned it.
--
-- Adding the value to AuditRecommendationChangeLog.ChangeType in Java is NOT
-- enough on its own. Without this migration the insert fails at runtime with:
--   violates check constraint "audit_recommendation_change_logs_change_type_check"
-- and the department's submit-to-auditor call surfaces as HTTP 500.
--
-- Keep this list in sync with AuditRecommendationChangeLog.ChangeType.

ALTER TABLE audit_recommendation_change_logs
    DROP CONSTRAINT IF EXISTS audit_recommendation_change_logs_change_type_check;

ALTER TABLE audit_recommendation_change_logs
    ADD CONSTRAINT audit_recommendation_change_logs_change_type_check
    CHECK (change_type IN ('CREATED', 'UPDATED', 'IMPLEMENTATION_STATUS_CHANGED',
                           'WORKFLOW_STATUS_CHANGED', 'DEADLINE_MODIFIED', 'REASSIGNED',
                           'DEPARTMENT_ASSESSMENT_CHANGED'));
