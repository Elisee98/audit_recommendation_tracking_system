-- =============================================================================
-- Create the QMS Team Leader user (role: TEAM_LEADER_QMS)
-- =============================================================================
-- Run this in pgAdmin Query Tool (or psql) connected to the SAME database as the
-- app (see application.properties: usually auditdb).
--
-- This is a one-off manual script — it is NOT hardcoded in the application and
-- NOT auto-run at startup. The password is hashed at insert time via pgcrypto,
-- so no pre-baked hash is stored in the repo.
--
-- Prerequisites: pgcrypto extension (provides crypt / gen_salt for bcrypt).
-- If you see "function gen_salt(unknown) does not exist", run the CREATE EXTENSION line first.
-- =============================================================================

BEGIN;

CREATE EXTENSION IF NOT EXISTS pgcrypto;

-- >>> EDIT THESE VALUES <<<
-- QMS Team Leader login email:
--   Example: 'qms.leader@rra.gov.rw'
-- Plain-text password (will be stored as a bcrypt hash):
--   Example: 'ChangeMe_2026!'

INSERT INTO users (user_id, email, phone, password, role, department, is_temp_password, otp_enabled, created_at, updated_at)
SELECT
    'qms_leader001',
    'qms.leader@rra.gov.rw',
    '0780000000',
    crypt('ChangeMe_2026!', gen_salt('bf', 10)),
    'TEAM_LEADER_QMS',
    'Internal audit and Integrity Department (IAID)',
    false,
    false,
    NOW(),
    NOW()
WHERE NOT EXISTS (
    SELECT 1 FROM users
    WHERE lower(trim(email)) = lower(trim('qms.leader@rra.gov.rw'))
       OR user_id = 'qms_leader001'
);

COMMIT;

-- Verify the QMS Team Leader was created
SELECT id, user_id, email, role, department
FROM users
WHERE role = 'TEAM_LEADER_QMS';

-- Instructions:
-- 1. Edit the email / user_id / phone / password values above to your own.
-- 2. Run this script in pgAdmin (Query Tool) or psql against the app database.
-- 3. Log in with the email/password you set. OTP is disabled for this account.
-- 4. Alternatively, create the same user through User Management -> Create User
--    and pick the "TEAM_LEADER_QMS" role — no SQL needed.
