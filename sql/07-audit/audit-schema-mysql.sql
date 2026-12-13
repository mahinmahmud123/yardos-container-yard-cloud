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
    UNIQUE KEY uk_audit_event_no (event_no),
    KEY idx_audit_created (created_at),
    KEY idx_audit_action (action),
    KEY idx_audit_actor (actor)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
