-- Backup metadata parity: the size column must be named file_size_bytes.
--
-- Why this migration exists:
--   * V001 created `file_size` while the entity (Backup#fileSizeBytes) is
--     annotated @Column(name = "file_size_bytes"), matching the monolith
--     Backup entity and the monolith V001 baseline.
--   * With JPA_DDL_AUTO=validate the mismatch failed schema validation on any
--     database that did not carry both columns.
--
-- The migration is idempotent and preserves existing rows: it adds the parity
-- column, copies any legacy values across, then drops the legacy column.

ALTER TABLE backups
    ADD COLUMN IF NOT EXISTS file_size_bytes BIGINT;

DO $$
BEGIN
    IF EXISTS (
        SELECT 1
        FROM information_schema.columns
        WHERE table_schema = current_schema()
          AND table_name = 'backups'
          AND column_name = 'file_size'
    ) THEN
        UPDATE backups
        SET file_size_bytes = file_size
        WHERE file_size_bytes IS NULL
          AND file_size IS NOT NULL;

        ALTER TABLE backups DROP COLUMN file_size;
    END IF;
END $$;