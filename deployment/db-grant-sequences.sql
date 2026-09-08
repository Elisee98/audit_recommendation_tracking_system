-- ─────────────────────────────────────────────────────────────────────────────
-- DB GRANT SCRIPT — fix "permission denied for sequence ..." errors
--
-- Context:
--   The ARTS backend connects to PostgreSQL as an application user (default:
--   arts_app). Application users commonly have SELECT/INSERT/UPDATE/DELETE on
--   the tables (granted by the schema owner) but NOT the USAGE privilege on the
--   underlying sequences that back the tables' serial/identity primary keys.
--   As a result every insert fails with:
--       ERROR: permission denied for sequence <tablename>_id_seq
--
-- Fix:
--   Run once per database, connected as a SUPERUSER / DBA who owns the schema
--   (e.g. `postgres`). Safely (re/runs: grants are idempotent), grants USAGE and
--   SELECT to the application user on every sequence in the public schema.
--
-- Usage (from the PostgreSQL bin directory):
--   psql -U postgres -h 127.0.0.1 -d auditdb -f db-grant-sequences.sql
--
-- Or drop the script and run the short form:
--   GRANT USAGE, SELECT ON ALL SEQUENCES IN SCHEMA public TO arts_app;
--   ALTER DEFAULT PRIVILEGES IN SCHEMA public GRANT USAGE, SELECT ON SEQUENCES TO arts_app;
--
-- ⚠  SECURITY NOTE
--   Do NOT hand ownership of the tables / sequences to the application user.
--   Keeping them owned by a DBA and merely granting DML on tables + USAGE on
--   sequences is the least-privilege setup. The ALTER DEFAULT PRIVILEGES line
--   below ensures any sequence created later is also usable by arts_app.
-- ─────────────────────────────────────────────────────────────────────────────

GRANT USAGE, SELECT ON ALL SEQUENCES IN SCHEMA public TO arts_app;
ALTER DEFAULT PRIVILEGES IN SCHEMA public
    GRANT USAGE, SELECT ON SEQUENCES TO arts_app;