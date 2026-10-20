-- Change-log email parity (moved here from V003, which must never be edited
-- after release — Flyway validates checksums of applied migrations).
-- Numbered V010 because V009 was already taken by
-- V009__widen_recommendation_report_scope.sql; two migrations sharing a version
-- abort startup with "Found more than one migration with version 009".
--
-- V001 created audit_recommendation_change_logs / administrative_change_logs
-- with the monolith's legacy BIGINT id columns (changed_by_user_id /
-- admin_user_id) while the JPA entities map changed_by_email/changed_by_name
-- and admin_user_email/admin_user_name. On a migration-created database the
-- entity columns were absent, so every create/update aborted mid-transaction
-- and surfaced as HTTP 500 on save/submit.
--
-- Fully idempotent and safe on both shapes:
--   * legacy table (id columns present): backfill, enforce NOT NULL, drop id
--   * entity-shaped table (Hibernate-era): backfill any NULLs, enforce NOT NULL

ALTER TABLE audit_recommendation_change_logs
    ADD COLUMN IF NOT EXISTS changed_by_email VARCHAR(255);

ALTER TABLE audit_recommendation_change_logs
    ADD COLUMN IF NOT EXISTS changed_by_name VARCHAR(255);

ALTER TABLE administrative_change_logs
    ADD COLUMN IF NOT EXISTS admin_user_email VARCHAR(255);

ALTER TABLE administrative_change_logs
    ADD COLUMN IF NOT EXISTS admin_user_name VARCHAR(255);

DO $$
BEGIN
    UPDATE audit_recommendation_change_logs
       SET changed_by_email = COALESCE(changed_by_email, 'system@rra.gov.rw')
     WHERE changed_by_email IS NULL;
    ALTER TABLE audit_recommendation_change_logs
        ALTER COLUMN changed_by_email SET NOT NULL;
    IF EXISTS (SELECT 1 FROM information_schema.columns
               WHERE table_name = 'audit_recommendation_change_logs'
                 AND column_name = 'changed_by_user_id') THEN
        ALTER TABLE audit_recommendation_change_logs
            DROP COLUMN IF EXISTS changed_by_user_id;
    END IF;

    UPDATE administrative_change_logs
       SET admin_user_email = COALESCE(admin_user_email, 'system@rra.gov.rw')
     WHERE admin_user_email IS NULL;
    ALTER TABLE administrative_change_logs
        ALTER COLUMN admin_user_email SET NOT NULL;
    IF EXISTS (SELECT 1 FROM information_schema.columns
               WHERE table_name = 'administrative_change_logs'
                 AND column_name = 'admin_user_id') THEN
        ALTER TABLE administrative_change_logs
            DROP COLUMN IF EXISTS admin_user_id;
    END IF;
END $$;
