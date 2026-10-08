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
--
-- Change-log parity: V001 created audit_recommendation_change_logs with the
-- monolith's legacy column names (changed_by_user_id BIGINT) while the entity
-- maps changed_by_email/changed_by_name. Without this alignment every
-- create/update aborts mid-transaction (missing changed_by_email) and surfaces
-- as HTTP 500 on save/submit.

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

-- Change-log parity (see header): align the legacy change-log table with the
-- entity's changed_by_email/changed_by_name mapping. Idempotent and safe on
-- databases that already carry either naming.
ALTER TABLE audit_recommendation_change_logs
    ADD COLUMN IF NOT EXISTS changed_by_email VARCHAR(255);

ALTER TABLE audit_recommendation_change_logs
    ADD COLUMN IF NOT EXISTS changed_by_name VARCHAR(255);

-- Backfill + relax legacy NOT NULLs only when the legacy columns exist, so a
-- fresh V001 database (no legacy columns) and an old one both migrate cleanly.
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM information_schema.columns
               WHERE table_name = 'audit_recommendation_change_logs'
                 AND column_name = 'changed_by_user_id') THEN
        UPDATE audit_recommendation_change_logs
           SET changed_by_email = COALESCE(changed_by_email, 'system@rra.gov.rw')
         WHERE changed_by_email IS NULL;
        ALTER TABLE audit_recommendation_change_logs
            ALTER COLUMN changed_by_email SET NOT NULL;
        ALTER TABLE audit_recommendation_change_logs
            DROP COLUMN IF EXISTS changed_by_user_id;
    ELSE
        ALTER TABLE audit_recommendation_change_logs
            ALTER COLUMN changed_by_email SET NOT NULL;
    END IF;
END $$;

-- Administrative log parity: V001 used admin_user_id BIGINT while the entity
-- maps admin_user_email/admin_user_name. Same treatment as above.
ALTER TABLE administrative_change_logs
    ADD COLUMN IF NOT EXISTS admin_user_email VARCHAR(255);

ALTER TABLE administrative_change_logs
    ADD COLUMN IF NOT EXISTS admin_user_name VARCHAR(255);

DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM information_schema.columns
               WHERE table_name = 'administrative_change_logs'
                 AND column_name = 'admin_user_id') THEN
        UPDATE administrative_change_logs
           SET admin_user_email = COALESCE(admin_user_email, 'system@rra.gov.rw')
         WHERE admin_user_email IS NULL;
        ALTER TABLE administrative_change_logs
            ALTER COLUMN admin_user_email SET NOT NULL;
        ALTER TABLE administrative_change_logs
            DROP COLUMN IF EXISTS admin_user_id;
    ELSE
        ALTER TABLE administrative_change_logs
            ALTER COLUMN admin_user_email SET NOT NULL;
    END IF;
END $$;

-- Dispatch/routing lookups now filter on these columns.
CREATE INDEX IF NOT EXISTS idx_audit_recommendations_target_department
    ON audit_recommendations (target_department);

CREATE INDEX IF NOT EXISTS idx_audit_recommendations_target_division
    ON audit_recommendations (target_division);

CREATE INDEX IF NOT EXISTS idx_audit_recommendations_target_unit
    ON audit_recommendations (target_unit);