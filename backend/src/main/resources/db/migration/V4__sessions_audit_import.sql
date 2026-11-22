CREATE TABLE refresh_sessions (
    id UUID PRIMARY KEY,
    user_id INTEGER NOT NULL REFERENCES users(id),
    token_hash VARCHAR(64) NOT NULL UNIQUE,
    expires_at TIMESTAMP WITH TIME ZONE NOT NULL,
    revoked BOOLEAN NOT NULL DEFAULT FALSE
);
CREATE INDEX idx_refresh_sessions_user ON refresh_sessions(user_id);
CREATE TABLE audit_events (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    username VARCHAR(50), event_type VARCHAR(50) NOT NULL,
    entity_type VARCHAR(100), entity_id UUID,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT now(),
    description VARCHAR(500) NOT NULL, correlation_id VARCHAR(100) NOT NULL
);
CREATE INDEX idx_audit_events_created ON audit_events(created_at);
CREATE TABLE csv_imports (
    id UUID PRIMARY KEY, user_id INTEGER NOT NULL REFERENCES users(id),
    payload TEXT NOT NULL, expires_at TIMESTAMP WITH TIME ZONE NOT NULL,
    applied BOOLEAN NOT NULL DEFAULT FALSE
);
ALTER TABLE requests ADD COLUMN external_code VARCHAR(100) UNIQUE;
UPDATE requests SET external_code = 'REQ-' || request_number;
CREATE INDEX idx_requests_title_lower ON requests(lower(title));
