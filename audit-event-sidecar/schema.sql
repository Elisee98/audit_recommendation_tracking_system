CREATE TABLE IF NOT EXISTS audit_event_logs (
    id BIGSERIAL PRIMARY KEY,
    user_id VARCHAR(255),
    user_email VARCHAR(255),
    action VARCHAR(160) NOT NULL,
    event_timestamp TIMESTAMP NOT NULL,
    source VARCHAR(40) NOT NULL,
    page_url TEXT,
    metadata JSONB NOT NULL DEFAULT '{}'::jsonb,
    ip_address VARCHAR(80),
    user_agent TEXT,
    created_at TIMESTAMP NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_audit_event_logs_created_at
    ON audit_event_logs (created_at DESC);

CREATE INDEX IF NOT EXISTS idx_audit_event_logs_user_email
    ON audit_event_logs (user_email);

CREATE INDEX IF NOT EXISTS idx_audit_event_logs_action
    ON audit_event_logs (action);
