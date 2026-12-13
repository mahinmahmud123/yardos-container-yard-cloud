CREATE TABLE IF NOT EXISTS audit_event (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    event_no VARCHAR(48) NOT NULL,
    actor VARCHAR(64) NOT NULL,
    action VARCHAR(48) NOT NULL,
    entity_type VARCHAR(32),
    entity_id VARCHAR(64),
    result VARCHAR(16) NOT NULL,
    detail VARCHAR(500),
    source VARCHAR(64),
    instance_port INT,
    created_at TIMESTAMP NULL,
    CONSTRAINT uk_audit_event_no UNIQUE (event_no)
);
