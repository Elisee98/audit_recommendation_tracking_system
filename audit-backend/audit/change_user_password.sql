-- =============================================================================
-- Change a user's password in PostgreSQL (compatible with Spring BCrypt)
-- =============================================================================
-- Run this in pgAdmin Query Tool (or psql) connected to the SAME database as the
-- app (see application.properties: usually auditdb).
--
-- Prerequisites: pgcrypto extension (provides crypt / gen_salt for bcrypt).
-- If you see "function gen_salt(unknown) does not exist", run the CREATE EXTENSION line first.
-- =============================================================================

BEGIN;

CREATE EXTENSION IF NOT EXISTS pgcrypto;

-- >>> EDIT THESE TWO VALUES <<<
-- New password (plain text — will be stored as a bcrypt hash):
--   Example: 'QmsAuditor2024'
-- User email (must match the row in users.email):
--   Example: 'qms.auditor@rra.gov.rw'

UPDATE users
SET
    password = crypt('QmsAuditor2024', gen_salt('bf', 10)),
    is_temp_password = false,
    updated_at = NOW()
WHERE lower(trim(email)) = lower(trim('qms.auditor@rra.gov.rw'));

-- Optional: see how many rows were updated (should be 1). In pgAdmin, check Messages tab.
-- If 0 rows: wrong database, wrong email, or email has different spelling.

COMMIT;

-- =============================================================================
-- Examples (copy/paste one block at a time after editing passwords/emails)
-- =============================================================================
/*
UPDATE users
SET password = crypt('QmsLeader2024', gen_salt('bf', 10)),
    is_temp_password = false,
    updated_at = NOW()
WHERE lower(trim(email)) = lower(trim('qms.leader@rra.gov.rw'));

UPDATE users
SET password = crypt('admin123', gen_salt('bf', 10)),
    is_temp_password = false,
    updated_at = NOW()
WHERE lower(trim(email)) = lower(trim('admin@rra.gov.rw'));
*/
