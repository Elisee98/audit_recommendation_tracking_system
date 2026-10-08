-- Widens four audit_recommendations columns from VARCHAR(255) to TEXT.
--
-- The frontend merges several findings into ONE recommendation record, and joins
-- multi-value lists into single strings (see audit-frontend AuditEntry.js):
--   finding_title    -> "Finding N: <title>" for every finding, joined by newline
--   responsible_staff -> per-finding responsible staff, joined by "; "
--   audit_team       -> every auditor's full name, joined by "; "
--   auditor_follow_up -> joined follow-up list
-- Those concatenations exceed 255 characters as soon as there are a few
-- findings or auditors, so the insert aborts at runtime with:
--   SQLState: 22001
--   ERROR: value too long for type character varying(255)
-- and the submit-to-director call surfaces as HTTP 500.
--
-- The other long-text fields (description, recommendation, recommendation_detail,
-- corrective_actions) are already TEXT, so only these four need widening.
--
-- Widening VARCHAR -> TEXT is a lossless, non-rewriting conversion in
-- PostgreSQL; existing rows and all NOT NULL constraints are preserved.
-- Keep this list in sync with the TEXT mappings in AuditRecommendation.java.

ALTER TABLE audit_recommendations
    ALTER COLUMN finding_title TYPE TEXT,
    ALTER COLUMN responsible_staff TYPE TEXT,
    ALTER COLUMN audit_team TYPE TEXT,
    ALTER COLUMN auditor_follow_up TYPE TEXT;