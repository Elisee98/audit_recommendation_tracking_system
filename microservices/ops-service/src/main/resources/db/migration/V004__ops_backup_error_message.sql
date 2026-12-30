-- Track why a backup failed (pg_dump exit code + stderr) so the admin UI can
-- surface it instead of a bare FAILED badge. Additive only: nullable column.
ALTER TABLE backups ADD COLUMN IF NOT EXISTS error_message TEXT;
