-- Adds the auditor display name recorded at validation time.
-- Idempotent: safe to re-run on databases where a previous attempt
-- created the column without IF NOT EXISTS.
ALTER TABLE department_responses
    ADD COLUMN IF NOT EXISTS auditor_validated_by_name VARCHAR(255);
