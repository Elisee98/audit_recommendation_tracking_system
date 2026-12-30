-- Widens audit_recommendations.report_scope from VARCHAR(255) to TEXT.
--
-- "Scope of the Audit Report" is a free-text textarea in audit-frontend
-- (AuditEntry.js), so it legitimately exceeds 255 characters. Submitting a
-- recommendation whose scope ran past 255 aborted the insert with:
--   SQLState: 22001
--   ERROR: value too long for type character varying(255)
-- which surfaced as HTTP 500 on submit-to-director.
--
-- This is the same defect V008 fixed for finding_title / responsible_staff /
-- audit_team / auditor_follow_up; report_scope was the remaining column that
-- the frontend fills with unbounded user text.
--
-- VARCHAR -> TEXT is a lossless, non-rewriting conversion in PostgreSQL and
-- preserves the existing data. Keep in sync with AuditRecommendation.java.

ALTER TABLE audit_recommendations
    ALTER COLUMN report_scope TYPE TEXT;