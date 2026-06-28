-- Optional manual run (e.g. psql/pgAdmin). The app also runs these ALTERs at startup
-- via EvidenceStandaloneSchemaRunner.java.
--
-- Hibernate ddl-auto=update does not always drop NOT NULL on existing columns.

ALTER TABLE evidence ALTER COLUMN audit_recommendation_id DROP NOT NULL;
ALTER TABLE evidence ALTER COLUMN file_name DROP NOT NULL;
ALTER TABLE evidence ALTER COLUMN file_path DROP NOT NULL;
