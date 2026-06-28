-- Add SIGNUP_REQUEST_RECEIVED and SIGNUP_REQUEST_DECIDED to notifications_notification_type_check
-- Hibernate ddl-auto=update does NOT update existing CHECK constraints.
--
-- Run on PostgreSQL as a privileged user:
--   psql -d auditdb -f add_signup_notification_types.sql

BEGIN;

-- Drop the existing check constraint
ALTER TABLE notifications
  DROP CONSTRAINT IF EXISTS notifications_notification_type_check;

-- Recreate with the full allowed set including the two new signup types
ALTER TABLE notifications
  ADD CONSTRAINT notifications_notification_type_check
  CHECK (
    notification_type IN (
      'RECOMMENDATION_UPLOADED',
      'RECOMMENDATION_SUBMITTED',
      'RECOMMENDATION_UPDATED',
      'RECOMMENDATION_VALIDATED',
      'WORKFLOW_STATUS_CHANGED',
      'STANDALONE_EVIDENCE_SUBMITTED',
      'SIGNUP_REQUEST_RECEIVED',
      'SIGNUP_REQUEST_DECIDED'
    )
  );

COMMIT;
