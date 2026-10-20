-- Department's own implementation assessment, captured when the focal person
-- submits (or resubmits) their evidence response.
--
-- Kept deliberately separate from audit_recommendations.implementation_status,
-- which is owned by Internal Audit and overwritten by the auditor's verdict on
-- approval (see DepartmentResponseService.validateByAuditor). Keeping the
-- department claim in its own columns preserves both statements so a
-- disagreement between claim and auditor finding stays auditable.
--
-- Nullable: existing responses predate this feature and must remain valid.
ALTER TABLE department_responses
    ADD COLUMN IF NOT EXISTS department_claimed_status VARCHAR(255),
    ADD COLUMN IF NOT EXISTS department_claimed_status_justification TEXT,
    ADD COLUMN IF NOT EXISTS department_claimed_status_by VARCHAR(255),
    ADD COLUMN IF NOT EXISTS department_claimed_status_by_name VARCHAR(255),
    ADD COLUMN IF NOT EXISTS department_claimed_status_at TIMESTAMP;
