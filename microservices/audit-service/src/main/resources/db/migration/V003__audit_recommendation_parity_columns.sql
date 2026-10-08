-- Audit-domain parity: columns the JPA entity declares but V001 never created.
--
-- Why this migration exists:
--   * V001 was written as a hand-trimmed baseline and omitted the granular
--     routing columns added to the monolith by V006-V009.
--   * The entity has always declared them, so the service could only boot on a
--     database that Hibernate had previously created with ddl-auto=update.
--   * With JPA_DDL_AUTO=validate (the default here and in docker-compose.yml)
--     a fresh database failed schema validation on startup.
--
-- Column names match the monolith migrations exactly so a cut-over in either
-- direction needs no data translation:
--   assigned_auditee_ids       <- monolith V006__add_assigned_auditee_ids.sql
--   target_department          <- monolith V007__add_target_department.sql
--   target_division            <- monolith V008__add_target_division.sql
--   target_unit                <- monolith V009__add_target_unit.sql
--   uploaded_by_user_email     <- monolith-only (created by Hibernate ddl-auto=update)
--   validated_by_user_email    <- monolith-only (created by Hibernate ddl-auto=update)

ALTER TABLE audit_recommendations
    ADD COLUMN IF NOT EXISTS target_department VARCHAR(255);

ALTER TABLE audit_recommendations
    ADD COLUMN IF NOT EXISTS target_division VARCHAR(255);

ALTER TABLE audit_recommendations
    ADD COLUMN IF NOT EXISTS target_unit VARCHAR(255);

ALTER TABLE audit_recommendations
    ADD COLUMN IF NOT EXISTS assigned_auditee_ids VARCHAR(2000);

ALTER TABLE audit_recommendations
    ADD COLUMN IF NOT EXISTS uploaded_by_user_email VARCHAR(255);

ALTER TABLE audit_recommendations
    ADD COLUMN IF NOT EXISTS validated_by_user_email VARCHAR(255);

-- Dispatch/routing lookups now filter on these columns.
CREATE INDEX IF NOT EXISTS idx_audit_recommendations_target_department
    ON audit_recommendations (target_department);

CREATE INDEX IF NOT EXISTS idx_audit_recommendations_target_division
    ON audit_recommendations (target_division);

CREATE INDEX IF NOT EXISTS idx_audit_recommendations_target_unit
    ON audit_recommendations (target_unit);