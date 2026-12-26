CREATE TABLE audit_logs (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    action VARCHAR(80) NOT NULL,
    resource_type VARCHAR(80) NOT NULL,
    resource_id VARCHAR(120),
    description VARCHAR(1000) NOT NULL,
    occurred_at TIMESTAMPTZ NOT NULL,
    result VARCHAR(16) NOT NULL
);

CREATE INDEX idx_audit_logs_user_time ON audit_logs (user_id, occurred_at DESC);
CREATE INDEX idx_audit_logs_action_time ON audit_logs (action, occurred_at DESC);
