-- Ops & Backups stage: monolith-parity backup metadata.
-- Aligns the ops-service Backup model with the monolith entity:
--   - adds backup_type, description, restored_at, restored_by, backup_file_name, backup_file_path
--   - renames the status values to the monolith enum (RUNNING -> IN_PROGRESS)
--   - drops the interim columns replaced by the monolith shape

ALTER TABLE backups ADD COLUMN backup_type VARCHAR(32) NOT NULL DEFAULT 'MANUAL';
ALTER TABLE backups ADD COLUMN description TEXT;
ALTER TABLE backups ADD COLUMN restored_at TIMESTAMP;
ALTER TABLE backups ADD COLUMN restored_by VARCHAR(255);
ALTER TABLE backups ADD COLUMN backup_file_name VARCHAR(255);
ALTER TABLE backups ADD COLUMN backup_file_path VARCHAR(1024);

-- Backfill the previous shape (best effort; old rows keep their relative path
-- and the service resolves relative paths against the storage directory).
UPDATE backups SET status = 'IN_PROGRESS' WHERE status = 'RUNNING';
UPDATE backups SET backup_file_name = COALESCE(file_name, stored_name) WHERE backup_file_name IS NULL;
UPDATE backups SET backup_file_path = COALESCE(backup_file_path, stored_name) WHERE backup_file_path IS NULL;

-- New rows: the service sets IN_PROGRESS explicitly before running pg_dump.
ALTER TABLE backups ALTER COLUMN status SET DEFAULT 'IN_PROGRESS';

-- Columns replaced by the monolith-parity shape.
ALTER TABLE backups DROP COLUMN file_name;
ALTER TABLE backups DROP COLUMN stored_name;
ALTER TABLE backups DROP COLUMN is_deleted;
ALTER TABLE backups DROP COLUMN message;
ALTER TABLE backups DROP COLUMN completed_at;