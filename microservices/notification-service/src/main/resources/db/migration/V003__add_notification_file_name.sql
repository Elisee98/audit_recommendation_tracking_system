-- Adds the uploaded file name to notifications so an evidence notification can be
-- tied to the actual document.
--
-- Evidence notifications previously carried the file name only inside the free-text
-- `message`, and the subject was the constant "Evidence uploaded". Auditors receiving
-- several document uploads therefore could not tell which file a notification referred
-- to. The producer (evidence-service) now sends the file name structurally and puts it
-- in the subject as well.
--
-- subject and title are widened to TEXT because they now embed the file name and the
-- recommendation reference; leaving them at VARCHAR(255) would only trade the previous
-- truncation bug for a new one on long file names.

ALTER TABLE notifications
    ADD COLUMN IF NOT EXISTS file_name TEXT;

ALTER TABLE notifications
    ALTER COLUMN subject TYPE TEXT;

ALTER TABLE notifications
    ALTER COLUMN title TYPE TEXT;