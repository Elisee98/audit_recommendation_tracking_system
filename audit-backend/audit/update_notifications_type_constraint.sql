-- Fix notifications_notification_type_check to allow STANDALONE_EVIDENCE_SUBMITTED
-- Hibernate ddl-auto=update does NOT update existing CHECK constraints.
--
-- Run on PostgreSQL as a privileged user:
--   psql -d auditdb -f update_notifications_type_constraint.sql

BEGIN;

-- Drop the existing check constraint if present
ALTER TABLE notifications
  DROP CONSTRAINT IF EXISTS notifications_notification_type_check;

-- Recreate with the full allowed set
ALTER TABLE notifications
  ADD CONSTRAINT notifications_notification_type_check
  CHECK (
    notification_type IN (
      'RECOMMENDATION_UPLOADED',
      'RECOMMENDATION_SUBMITTED',
      'RECOMMENDATION_UPDATED',
      'RECOMMENDATION_VALIDATED',
      'WORKFLOW_STATUS_CHANGED',
      'STANDALONE_EVIDENCE_SUBMITTED'
    )
  );

COMMIT;

