-- Recommendation ownership queue: assigned responsible auditor(s) per
-- department. Populated on creation by AuditRecommendationService from the
-- department's responsible-auditor roster (auth-service). Not nullable for
-- legacy rows: unassigned recommendations stay visible only to the uploader.
ALTER TABLE audit_recommendations
    ADD COLUMN IF NOT EXISTS assigned_auditor_emails VARCHAR(1000);

CREATE INDEX IF NOT EXISTS idx_audit_recommendations_assigned_auditor_emails
    ON audit_recommendations (assigned_auditor_emails);
