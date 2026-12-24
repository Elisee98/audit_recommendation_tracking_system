ALTER TABLE audit_recommendations
    ADD COLUMN IF NOT EXISTS create_request_key VARCHAR(100);

CREATE UNIQUE INDEX IF NOT EXISTS uq_audit_recommendations_create_request_key
    ON audit_recommendations (create_request_key)
    WHERE create_request_key IS NOT NULL;
