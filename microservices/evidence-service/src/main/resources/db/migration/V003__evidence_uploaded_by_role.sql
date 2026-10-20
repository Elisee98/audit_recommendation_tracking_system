-- Records who uploaded each evidence file, so the viewer can separate the
-- auditee's "Evidence of Implementation" from the auditor's "Appendix".
--
-- The frontend already grouped on `uploadedByRole`, but the column did not
-- exist, so AUDITOR_ROLES.has(undefined) was always false and every file was
-- labelled as auditee evidence.
--
-- Nullable and intentionally not backfilled: historical rows cannot be
-- attributed from this database alone (the uploader's account lives in
-- auth_db), and guessing would mislabel real audit records. Existing rows stay
-- NULL and keep rendering as auditee evidence until re-uploaded.
ALTER TABLE evidence
    ADD COLUMN IF NOT EXISTS uploaded_by_role VARCHAR(64);
